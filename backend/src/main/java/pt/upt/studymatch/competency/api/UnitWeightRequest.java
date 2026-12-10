package pt.upt.studymatch.competency.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** All the competency weights of one course unit (#175); they replace the current ones. An empty list removes them. */
public record UnitWeightRequest(
    @NotNull(message = "weights is required")
    List<@Valid Weight> weights
) {
    public record Weight(
        @NotBlank(message = "competencyCode is required")
        String competencyCode,
        @NotNull(message = "weight is required")
        Double weight
    ) {
    }
}
