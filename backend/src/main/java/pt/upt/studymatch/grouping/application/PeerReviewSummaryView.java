package pt.upt.studymatch.grouping.application;

/** What the teacher sees per reviewed student of a context (#178): no reviewer and no comment. */
public record PeerReviewSummaryView(Long studentId, String number, String name, double averageScore, long reviews) {
}
