package pt.upt.studymatch.grouping.api;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import pt.upt.studymatch.grouping.domain.MatchingConstraint;

import java.util.List;

public record GroupingConstraintRequest(
    @NotNull(message = "type is required")
    MatchingConstraint.Type type,

    @NotNull(message = "studentIds is required")
    @NotEmpty(message = "studentIds must not be empty")
    List<Long> studentIds
) {
}
