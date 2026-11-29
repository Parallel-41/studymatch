package pt.upt.studymatch.grouping.api;

import pt.upt.studymatch.grouping.domain.GroupingConstraint;
import pt.upt.studymatch.grouping.domain.MatchingConstraint;

import java.util.List;

/** Shape of GroupingConstraint in ADR-0004: { id, type, studentIds }. */
public record GroupingConstraintResponse(
    Long id,
    MatchingConstraint.Type type,
    List<Long> studentIds
) {
    public static GroupingConstraintResponse from(GroupingConstraint constraint) {
        return new GroupingConstraintResponse(
            constraint.getId(),
            constraint.getType(),
            constraint.getStudentIds()
        );
    }
}
