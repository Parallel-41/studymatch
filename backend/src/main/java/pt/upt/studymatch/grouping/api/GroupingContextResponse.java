package pt.upt.studymatch.grouping.api;

import pt.upt.studymatch.grouping.domain.GroupingContext;

import java.time.Instant;
import java.util.List;

/** Shape of docs/api/examples/grouping-context.json (ADR-0004). */
public record GroupingContextResponse(
    Long id,
    String name,
    String description,
    Instant createdAt,
    List<Long> studentIds
) {
    public static GroupingContextResponse from(GroupingContext context) {
        return new GroupingContextResponse(
            context.getId(),
            context.getName(),
            context.getDescription(),
            context.getCreatedAt(),
            context.getStudentIds()
        );
    }
}
