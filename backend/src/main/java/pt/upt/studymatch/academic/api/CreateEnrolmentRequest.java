package pt.upt.studymatch.academic.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CreateEnrolmentRequest(
    @NotBlank String courseUnitCode,
    @NotBlank @Pattern(regexp = "\\d{4}/\\d{2}") String academicYear
) {}
