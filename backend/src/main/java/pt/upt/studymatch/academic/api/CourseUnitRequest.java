package pt.upt.studymatch.academic.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Create or edit a course unit (#175). Without teacherIds the unit has no teachers. */
public record CourseUnitRequest(
    @NotBlank(message = "code is required") @Size(max = 20, message = "code must have at most 20 characters")
    String code,
    @NotBlank(message = "name is required") @Size(max = 255, message = "name must have at most 255 characters")
    String name,
    @Min(value = 1, message = "curricularYear must be between 1 and 5") @Max(value = 5, message = "curricularYear must be between 1 and 5")
    int curricularYear,
    @Min(value = 1, message = "semester must be 1 or 2") @Max(value = 2, message = "semester must be 1 or 2")
    int semester,
    @Min(value = 1, message = "ects must be positive")
    int ects,
    @NotNull(message = "programmeId is required")
    Long programmeId,
    List<Long> teacherIds
) {
}
