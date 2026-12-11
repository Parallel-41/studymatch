package pt.upt.studymatch.grouping.application;

/** The student already reviewed this group mate in this formation (#178, 409). */
public class DuplicatePeerReviewException extends RuntimeException {

    public DuplicatePeerReviewException() {
        super("You already reviewed this group mate.");
    }
}
