package pt.upt.studymatch.grouping.domain;

/** A move in a formation that would break the group sizes or the teacher's constraints (422, #192). */
public class InvalidMoveException extends RuntimeException {

    public InvalidMoveException(String message) {
        super(message);
    }
}
