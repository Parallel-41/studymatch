package pt.upt.studymatch.grouping.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.grouping.domain.ConstraintSet;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.domain.MatchingConstraint;
import pt.upt.studymatch.grouping.domain.UnsatisfiableConstraintsException;
import pt.upt.studymatch.grouping.infrastructure.GroupingConstraintRepository;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class GroupingConstraintService {

    private final GroupingContextService contextService;
    private final GroupingConstraintRepository constraintRepository;

    public GroupingConstraintService(
        GroupingContextService contextService,
        GroupingConstraintRepository constraintRepository
    ) {
        this.contextService = contextService;
        this.constraintRepository = constraintRepository;
    }

    public List<GroupingConstraint> findAllByContext(Long contextId) {
        return findAllByContext(contextId, null);
    }

    public List<GroupingConstraint> findAllByContext(Long contextId, AuthenticatedUser actor) {
        if (actor == null) {
            contextService.findById(contextId);
        } else {
            contextService.findById(contextId, actor);
        }
        return constraintRepository.findAllByContextIdOrderByIdAsc(contextId);
    }

    /** Validates and stores a TOGETHER or APART rule (ADR-0004, D3): rejects invalid/contradictory rules with 400. */
    @Transactional
    public GroupingConstraint add(Long contextId, MatchingConstraint.Type type, List<Long> studentIds) {
        return add(contextId, type, studentIds, null);
    }

    @Transactional
    public GroupingConstraint add(
        Long contextId,
        MatchingConstraint.Type type,
        List<Long> studentIds,
        AuthenticatedUser actor
    ) {
        GroupingContext context = actor == null
            ? contextService.findById(contextId)
            : contextService.findById(contextId, actor);
        context.ensureEditable();
        MatchingConstraint candidate = toDomainConstraint(type, studentIds);

        List<GroupingConstraint> existing = constraintRepository.findAllByContextIdOrderByIdAsc(contextId);
        List<MatchingConstraint> combined = new ArrayList<>(existing.size() + 1);
        existing.forEach(rule -> combined.add(rule.toDomain()));
        combined.add(candidate);

        try {
            ConstraintSet.of(combined, context.getStudentIds());
        } catch (UnsatisfiableConstraintsException ex) {
            throw new IllegalArgumentException(ex.getMessage());
        }

        return constraintRepository.save(new GroupingConstraint(contextId, candidate));
    }

    @Transactional
    public void delete(Long contextId, Long constraintId) {
        delete(contextId, constraintId, null);
    }

    @Transactional
    public void delete(Long contextId, Long constraintId, AuthenticatedUser actor) {
        GroupingContext context = actor == null
            ? contextService.findById(contextId)
            : contextService.findById(contextId, actor);
        context.ensureEditable();
        GroupingConstraint constraint = constraintRepository.findByIdAndContextId(constraintId, contextId)
            .orElseThrow(() -> new GroupingConstraintNotFoundException(constraintId));
        constraintRepository.delete(constraint);
    }

    private static MatchingConstraint toDomainConstraint(MatchingConstraint.Type type, List<Long> studentIds) {
        if (type == null) {
            throw new IllegalArgumentException("type is required.");
        }
        if (studentIds == null) {
            throw new IllegalArgumentException("studentIds is required.");
        }
        Set<Long> unique = new LinkedHashSet<>();
        Set<Long> seen = new HashSet<>();
        for (Long studentId : studentIds) {
            if (studentId == null) {
                throw new IllegalArgumentException("studentIds must not contain null.");
            }
            if (!seen.add(studentId)) {
                throw new IllegalArgumentException("Student " + studentId + " appears more than once.");
            }
            unique.add(studentId);
        }
        return new MatchingConstraint(type, unique);
    }
}
