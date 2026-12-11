package pt.upt.studymatch.grouping.api;

import jakarta.validation.constraints.NotNull;

/** Body of {@code POST .../formations}: the generation to copy. */
public record FormationRequest(
    @NotNull(message = "generationId is required")
    Long generationId
) {
}
