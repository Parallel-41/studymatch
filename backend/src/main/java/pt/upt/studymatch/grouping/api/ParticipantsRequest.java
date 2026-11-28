package pt.upt.studymatch.grouping.api;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Request DTO that replaces the eligible students of a grouping context. */
public record ParticipantsRequest(
    @NotNull(message = "studentIds is required")
    List<Long> studentIds
) {
}
