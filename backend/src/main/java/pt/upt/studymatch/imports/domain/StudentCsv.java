package pt.upt.studymatch.imports.domain;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads a CSV file of students (#179): UTF-8, the header of {@link #COLUMNS}, comma or semicolon (the one
 * Excel writes in Portuguese), and quoted cells. The values are checked later.
 */
public final class StudentCsv {

    public static final List<String> COLUMNS =
        List.of("number", "name", "email", "registrationYear", "degreeProgramCode");

    public static final int MAX_ROWS = 1000;

    /** Excel writes it at the start of a UTF-8 CSV file. */
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    /** The cells of one student, as written, and the line where they start. */
    public record Row(int line, List<String> cells) {

        private boolean isBlank() {
            return cells.stream().allMatch(String::isBlank);
        }
    }

    private final String text;
    private final char separator;
    private final List<Row> rows = new ArrayList<>();
    private List<String> cells = new ArrayList<>();
    private final StringBuilder cell = new StringBuilder();
    private int line = 1;
    private int rowLine = 1;

    private StudentCsv(String text) {
        this.text = text;
        this.separator = text.lines().findFirst().orElse("").contains(";") ? ';' : ',';
    }

    /** @throws ImportFileException if the file cannot be read, or has no students or too many */
    public static List<Row> read(byte[] file) {
        List<Row> rows = new StudentCsv(decode(file)).split();
        if (rows.isEmpty()) {
            throw fileError(1, ImportError.Code.EMPTY_FILE, "The file is empty.");
        }
        if (!isHeader(rows.getFirst())) {
            throw fileError(1, ImportError.Code.HEADER, "The first line must be " + String.join(",", COLUMNS) + ".");
        }
        if (rows.size() == 1) {
            throw fileError(1, ImportError.Code.EMPTY_FILE, "The file has no students.");
        }
        if (rows.size() - 1 > MAX_ROWS) {
            throw fileError(rows.get(MAX_ROWS + 1).line(), ImportError.Code.TOO_MANY_ROWS,
                "The file must not have more than " + MAX_ROWS + " students.");
        }
        return List.copyOf(rows.subList(1, rows.size()));
    }

    private static String decode(byte[] file) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file)).toString();
            return text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw fileError(1, ImportError.Code.NOT_UTF8, "The file must be a text file in UTF-8.");
        }
    }

    private static boolean isHeader(Row row) {
        return String.join(",", row.cells().stream().map(String::strip).toList())
            .equalsIgnoreCase(String.join(",", COLUMNS));
    }

    private List<Row> split() {
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '"') {
                i = quotedCell(i + 1);
            } else if (c == separator) {
                endCell();
                i++;
            } else if (c == '\n' || c == '\r') {
                i += text.startsWith("\r\n", i) ? 2 : 1;
                endRow();
            } else {
                cell.append(c);
                i++;
            }
        }
        endRow();
        return rows;
    }

    /** Reads from after the opening quote; returns the index after the closing one. */
    private int quotedCell(int from) {
        if (!cell.isEmpty()) {
            throw brokenQuotes();
        }
        int i = from;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c != '"') {
                cell.append(c);
                // \r\n, \n and a lone \r each start a new line of the file
                line += c == '\n' || (c == '\r' && !text.startsWith("\r\n", i)) ? 1 : 0;
                i++;
            } else if (text.startsWith("\"\"", i)) {
                cell.append('"');
                i += 2;
            } else if (endsCell(i + 1)) {
                return i + 1;
            } else {
                throw brokenQuotes();
            }
        }
        throw brokenQuotes();
    }

    private boolean endsCell(int index) {
        return index == text.length() || text.charAt(index) == separator
            || text.charAt(index) == '\n' || text.charAt(index) == '\r';
    }

    private void endCell() {
        cells.add(cell.toString());
        cell.setLength(0);
    }

    private void endRow() {
        endCell();
        Row row = new Row(rowLine, cells);
        if (!row.isBlank()) {
            rows.add(row);
        }
        cells = new ArrayList<>();
        line++;
        rowLine = line;
    }

    private ImportFileException brokenQuotes() {
        return fileError(rowLine, ImportError.Code.QUOTES,
            "Line " + rowLine + ": a cell in quotes must start and end with them, and \" inside is written twice.");
    }

    private static ImportFileException fileError(int line, ImportError.Code code, String message) {
        return new ImportFileException(new ImportError(line, null, code, message));
    }
}
