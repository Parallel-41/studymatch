package pt.upt.studymatch.grouping.domain;

/** A peer review the rules refuse (#178): not a group mate, oneself, a score outside 1–5 or a long comment (422). */
public class InvalidPeerReviewException extends RuntimeException {

    public InvalidPeerReviewException(String message) {
        super(message);
    }
}
