package pt.upt.studymatch.academic.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import pt.upt.studymatch.academic.domain.AssessmentSeason;

import java.time.LocalDate;

public record EnrolmentAttemptRequest(
    @NotNull AssessmentSeason season,
    @Min(0) @Max(20) Integer grade,
    LocalDate date
) {}
