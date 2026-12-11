package pt.upt.studymatch.grouping.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request DTO for creating a grouping context. */
public record GroupingContextRequest(
    @NotBlank(message = "name is required")
    @Size(max = 120, message = "name must not exceed 120 characters")
    String name,

    @Size(max = 500, message = "description must not exceed 500 characters")
    String description,

    Long courseUnitId
) {
    public GroupingContextRequest(String name, String description) {
        this(name, description, null);
    }
}
