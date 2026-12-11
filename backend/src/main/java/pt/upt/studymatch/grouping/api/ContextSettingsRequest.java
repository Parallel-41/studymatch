package pt.upt.studymatch.grouping.api;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Body of {@code PUT /api/grouping-contexts/{id}/settings} and its answer (#189). */
public record ContextSettingsRequest(
    @NotNull(message = "minGroupSize is required")
    @Min(value = 2, message = "minGroupSize must be at least 2")
    Integer minGroupSize,
    @NotNull(message = "maxGroupSize is required")
    @Max(value = 10, message = "maxGroupSize must be at most 10")
    Integer maxGroupSize,
    @NotNull(message = "coverageWeight is required")
    @DecimalMin(value = "0", inclusive = false, message = "coverageWeight must be above 0")
    @DecimalMax(value = "1", message = "coverageWeight must be at most 1")
    Double coverageWeight,
    @NotNull(message = "balanceWeight is required")
    @DecimalMin(value = "0", message = "balanceWeight must be 0 or more")
    @DecimalMax(value = "1", message = "balanceWeight must be at most 1")
    Double balanceWeight
) {
}
