package pt.upt.studymatch.competency.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompetencyRequest(
    @NotBlank(message = "code is required") @Size(max = 30, message = "code must have at most 30 characters")
    String code,
    @NotBlank(message = "name is required") @Size(max = 120, message = "name must have at most 120 characters")
    String name,
    @NotBlank(message = "areaCode is required")
    String areaCode
) {
}
