package pt.upt.studymatch.grouping.api;

import jakarta.validation.constraints.PositiveOrZero;

/** Optional body of {@code POST .../generations}: a seed reproduces a previous generation. */
public record GenerationRequest(
    @PositiveOrZero(message = "seed must be zero or positive")
    Long seed
) {
}
