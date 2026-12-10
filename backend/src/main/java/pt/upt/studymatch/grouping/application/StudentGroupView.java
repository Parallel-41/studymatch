package pt.upt.studymatch.grouping.application;

import pt.upt.studymatch.grouping.application.GroupGenerationView.GroupView;
import pt.upt.studymatch.grouping.domain.GroupingContextStatus;

import java.time.Instant;

/** One line of {@code GET /api/students/{id}/groups}: the student's group in an accepted formation (#192). */
public record StudentGroupView(
    Long contextId,
    String contextName,
    GroupingContextStatus contextStatus,
    Long formationId,
    Instant acceptedAt,
    GroupView group
) {
}
