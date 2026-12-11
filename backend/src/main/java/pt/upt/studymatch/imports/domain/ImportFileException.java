package pt.upt.studymatch.imports.domain;

/** The file cannot be read as a list of students at all. */
public class ImportFileException extends RuntimeException {

    private final transient ImportError error;

    public ImportFileException(ImportError error) {
        super(error.message());
        this.error = error;
    }

    public ImportError getError() {
        return error;
    }
}
