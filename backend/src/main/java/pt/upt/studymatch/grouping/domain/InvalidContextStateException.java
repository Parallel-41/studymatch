package pt.upt.studymatch.grouping.domain;

/** Raised when an operation or state transition is not allowed in the context's current state (409). */
public class InvalidContextStateException extends RuntimeException {

    public InvalidContextStateException(String message) {
        super(message);
    }
}
