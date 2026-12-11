package pt.upt.studymatch.grouping.application;

/**
 * What the teacher sees per reviewed student of a context (#178): no reviewer and no comment.
 *
 * @param averageScore null below {@link PeerReviewService#MIN_REVIEWS} reviews, where it would show what one mate wrote
 */
public record PeerReviewSummaryView(Long studentId, String number, String name, Double averageScore, long reviews) {
}
