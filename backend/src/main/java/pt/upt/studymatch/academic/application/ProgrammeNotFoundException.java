package pt.upt.studymatch.academic.application;

public class ProgrammeNotFoundException extends RuntimeException {

    public ProgrammeNotFoundException(Long id) {
        super("Programme with id " + id + " not found");
    }
}
