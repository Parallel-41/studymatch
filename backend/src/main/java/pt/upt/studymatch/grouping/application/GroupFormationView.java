package pt.upt.studymatch.grouping.application;

import pt.upt.studymatch.grouping.application.GroupGenerationView.GroupView;

import java.time.Instant;
import java.util.List;

/**
 * A formation with its score and explanations recomputed from the generation snapshot (#192). The groups have
 * the shape of a generation's groups; their {@code id} is null because a formation stores no group rows.
 */
public record GroupFormationView(
    Long id,
    Long contextId,
    Long generationId,
    Instant createdAt,
    Instant acceptedAt,
    double score,
    List<GroupView> groups
) {
}
