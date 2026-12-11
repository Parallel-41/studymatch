package pt.upt.studymatch.imports.domain;

/**
 * One problem of an import file.
 *
 * @param line  the line in the file, 1 for the header
 * @param field the column, or null when the problem is the whole line or file
 * @param code  fixed, so that the interface can show its own text
 */
public record ImportError(int line, String field, Code code, String message) {

    public enum Code {
        EMPTY_FILE, NOT_UTF8, HEADER, QUOTES, TOO_MANY_ROWS,
        COLUMNS, REQUIRED, INVALID, UNKNOWN_PROGRAMME, REPEATED, ALREADY_EXISTS, FORMULA
    }
}
