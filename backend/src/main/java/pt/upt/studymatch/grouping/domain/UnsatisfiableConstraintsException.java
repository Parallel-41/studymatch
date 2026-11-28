package pt.upt.studymatch.grouping.domain;

/**
 * The teacher's constraints cannot all hold with the planned group sizes (ADR-0004, D3). Nothing is
 * generated; the API (#110) answers 422 with this message, which names the constraint that failed.
 */
public class UnsatisfiableConstraintsException extends RuntimeException {

    public UnsatisfiableConstraintsException(String message) {
        super(message);
    }
}
