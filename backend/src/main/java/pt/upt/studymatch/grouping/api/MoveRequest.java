package pt.upt.studymatch.grouping.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Body of {@code POST .../formations/{id}/moves}: who moves and to which group (numbers start at 1). */
public record MoveRequest(
    @NotNull(message = "studentId is required")
    Long studentId,
    @NotNull(message = "toGroup is required")
    @Positive(message = "toGroup must be 1 or more")
    Integer toGroup
) {
}
