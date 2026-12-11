package pt.upt.studymatch.academic.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProgrammeRequest(
    @NotBlank(message = "code is required") @Size(max = 20, message = "code must have at most 20 characters")
    String code,
    @NotBlank(message = "name is required") @Size(max = 255, message = "name must have at most 255 characters")
    String name
) {
}
