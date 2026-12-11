package pt.upt.studymatch.grouping.api;

import jakarta.validation.constraints.NotNull;

/** Body of {@code POST /api/students/{id}/peer-reviews}; the score range and the comment length are rules (422). */
public record PeerReviewRequest(
    @NotNull(message = "formationId is required")
    Long formationId,
    @NotNull(message = "revieweeId is required")
    Long revieweeId,
    @NotNull(message = "score is required")
    Integer score,
    String comment
) {
}
