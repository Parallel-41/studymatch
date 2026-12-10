package pt.upt.studymatch.grouping.application;

import pt.upt.studymatch.grouping.domain.GroupingContextStatus;

import java.time.Instant;
import java.util.List;

/**
 * One line of {@code GET /api/students/{id}/groups} (#192): the student's group in an accepted formation.
 * Group mates come with their name only; their levels and explanations stay in the teacher's formation view.
 */
public record StudentGroupView(
    Long contextId,
    String contextName,
    GroupingContextStatus contextStatus,
    Long formationId,
    Instant acceptedAt,
    int groupNumber,
    String groupExplanation,
    String explanation,
    List<Mate> members
) {

    public record Mate(Long studentId, String number, String name) {
    }
}
