package pt.upt.studymatch.competency.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Only the name of an area can change: its code is fixed by ADR-0003 and used by the self-assessment. */
public record CompetencyAreaRequest(
    @NotBlank(message = "name is required") @Size(max = 100, message = "name must have at most 100 characters")
    String name
) {
}
