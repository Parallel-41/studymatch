package pt.upt.studymatch.imports.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StudentCsvTest {

    private static final String HEADER = "number,name,email,registrationYear,degreeProgramCode\n";
    private static final String ANA = "a1,Ana Reis,ana@upt.pt,2024,LEI";
    private static final List<String> ANA_CELLS = List.of("a1", "Ana Reis", "ana@upt.pt", "2024", "LEI");

    private static List<StudentCsv.Row> read(String text) {
        return StudentCsv.read(text.getBytes(StandardCharsets.UTF_8));
    }

    private static ImportError fileErrorOf(byte[] file) {
        return assertThrows(ImportFileException.class, () -> StudentCsv.read(file)).getError();
    }

    private static ImportError fileErrorOf(String text) {
        return fileErrorOf(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String withRows(int rows) {
        StringBuilder text = new StringBuilder(HEADER);
        for (int i = 1; i <= rows; i++) {
            text.append("a").append(i).append(",Ana,ana").append(i).append("@upt.pt,2024,LEI\n");
        }
        return text.toString();
    }

    @Test
    void readsTheRowsWithTheirLineInTheFile() {
        assertEquals(List.of(new StudentCsv.Row(2, ANA_CELLS)), read(HEADER + ANA + "\n"));
    }

    @Test
    void theLastLineMayHaveNoLineBreak() {
        assertEquals(List.of(new StudentCsv.Row(2, ANA_CELLS)), read(HEADER + ANA));
    }

    @Test
    void acceptsSemicolonsWindowsLinesAndTheByteOrderMarkOfExcel() {
        String excel = "\uFEFF" + (HEADER + ANA + "\n").replace(',', ';').replace("\n", "\r\n");

        assertEquals(List.of(new StudentCsv.Row(2, ANA_CELLS)), read(excel));
    }

    @Test
    void theHeaderMayDifferInCaseAndSpaces() {
        assertEquals(1, read("Number, NAME ,email,registrationyear,degreeProgramCode\n" + ANA).size());
    }

    @Test
    void quotedCellsKeepSeparatorsQuotesAndLineBreaks() {
        List<StudentCsv.Row> rows = read(HEADER + "a1,\"Reis, \"\"Ana\"\"\nMaria\",ana@upt.pt,2024,LEI\n" + ANA);

        assertEquals("Reis, \"Ana\"\nMaria", rows.get(0).cells().get(1));
        assertEquals(4, rows.get(1).line(), "a line break inside quotes counts for the next line number");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n", "\r"})
    void everyKindOfLineBreakInsideQuotesCountsAsOneLine(String lineBreak) {
        List<StudentCsv.Row> rows = read(HEADER + "a1,\"Ana" + lineBreak + "Maria\",ana@upt.pt,2024,LEI\n" + ANA);

        assertEquals(4, rows.get(1).line());
    }

    @Test
    void emptyCellsAreKept() {
        assertEquals(List.of("", "", "x", "", ""), read(HEADER + ",\"\",x,,").getFirst().cells());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "   \n", ",,,,\n", "\r\n"})
    void blankLinesAreSkippedButCounted(String blank) {
        assertEquals(List.of(new StudentCsv.Row(3, ANA_CELLS)), read(HEADER + blank + ANA));
    }

    @ParameterizedTest(name = "{0} rows")
    @ValueSource(ints = {1, 2, 999, 1000})
    void acceptsFromOneTo1000Rows(int rows) {
        assertEquals(rows, read(withRows(rows)).size());
    }

    @Test
    void refuses1001Rows() {
        assertEquals(ImportError.Code.TOO_MANY_ROWS, fileErrorOf(withRows(1001)).code());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  \n ", "\uFEFF", HEADER, HEADER + "\n\n"})
    void refusesAFileWithoutStudents(String text) {
        assertEquals(ImportError.Code.EMPTY_FILE, fileErrorOf(text).code());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        ANA,
        "number,name,email,registrationYear\na1,Ana,ana@upt.pt,2024",
        "number,name,email,registrationYear,programme\n" + ANA,
        "name,number,email,registrationYear,degreeProgramCode\n" + ANA,
    })
    void refusesAFileWithoutTheHeader(String text) {
        assertEquals(new ImportError(1, null, ImportError.Code.HEADER,
            "The first line must be number,name,email,registrationYear,degreeProgramCode."), fileErrorOf(text));
    }

    @Test
    void refusesTextThatIsNotUtf8() {
        byte[] latin1 = (HEADER + "a1,João,joao@upt.pt,2024,LEI").getBytes(StandardCharsets.ISO_8859_1);

        assertEquals(ImportError.Code.NOT_UTF8, fileErrorOf(latin1).code());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '\0', value = {
        "a1,\"Ana,ana@upt.pt,2024,LEI",
        "a1,\"Ana\" Reis,ana@upt.pt,2024,LEI",
        "a1,Ana \"Reis\",ana@upt.pt,2024,LEI",
        "a1,\"Ana\"\"",
    })
    void refusesBrokenQuotesWithTheirLine(String row) {
        ImportError error = fileErrorOf(HEADER + ANA + "\n" + row);

        assertEquals(ImportError.Code.QUOTES, error.code());
        assertEquals(3, error.line());
    }
}
