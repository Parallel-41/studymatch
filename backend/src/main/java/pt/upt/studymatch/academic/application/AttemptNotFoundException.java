package pt.upt.studymatch.academic.application;

public class AttemptNotFoundException extends RuntimeException {
    public AttemptNotFoundException(Long id) {
        super("Attempt with id " + id + " not found");
    }
}
