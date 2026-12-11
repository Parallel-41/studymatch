package pt.upt.studymatch.grouping.application;

/** Raised when a user tries to access or modify a grouping context they do not own (403). */
public class ContextAccessDeniedException extends RuntimeException {

    public ContextAccessDeniedException(String message) {
        super(message);
    }
}
