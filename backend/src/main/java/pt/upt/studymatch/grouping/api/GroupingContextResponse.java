package pt.upt.studymatch.grouping.api;

import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.domain.GroupingContextStatus;

import java.time.Instant;
import java.util.List;

/** Shape of a grouping context response with owner and lifecycle status (ADR-0004, #174). */
public record GroupingContextResponse(
    Long id,
    String name,
    String description,
    Long courseUnitId,
    Long ownerAccountId,
    String ownerName,
    GroupingContextStatus status,
    Instant createdAt,
    List<Long> studentIds
) {
    public static GroupingContextResponse from(GroupingContext context) {
        return from(context, null);
    }

    public static GroupingContextResponse from(GroupingContext context, String ownerName) {
        return new GroupingContextResponse(
            context.getId(),
            context.getName(),
            context.getDescription(),
            context.getCourseUnit() == null ? null : context.getCourseUnit().getId(),
            context.getOwnerAccountId(),
            ownerName,
            context.getStatus(),
            context.getCreatedAt(),
            context.getStudentIds()
        );
    }
}
