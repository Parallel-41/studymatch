package pt.upt.studymatch.grouping.domain;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A teacher's rule for one generation (ADR-0004, D3): keep these students together, or keep every two of
 * them apart. Hard rules: the matcher never breaks them.
 *
 * <p>#114 stores and validates them when they are added (400); this record repeats the checks that do not
 * need the database so the matcher can trust its input.
 */
public record MatchingConstraint(Type type, Set<Long> studentIds) {

    /** A together set must fit in one group of the 4–5 rule. */
    public static final int MAX_TOGETHER = 5;
    public static final int MIN_STUDENTS = 2;

    public enum Type {
        TOGETHER,
        APART
    }

    public MatchingConstraint {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(studentIds, "studentIds");
        // contains(null) would throw on Set.of(...), so check element by element
        for (Long id : studentIds) {
            if (id == null) {
                throw new IllegalArgumentException("A constraint cannot contain a null student");
            }
        }
        if (studentIds.size() < MIN_STUDENTS) {
            throw new IllegalArgumentException("A constraint needs at least " + MIN_STUDENTS + " students");
        }
        if (type == Type.TOGETHER && studentIds.size() > MAX_TOGETHER) {
            throw new IllegalArgumentException(
                    "A together constraint has at most " + MAX_TOGETHER + " students, got " + studentIds.size());
        }
        studentIds = Set.copyOf(studentIds);
    }

    public static MatchingConstraint together(Long... studentIds) {
        return new MatchingConstraint(Type.TOGETHER, new LinkedHashSet<>(List.of(studentIds)));
    }

    public static MatchingConstraint apart(Long... studentIds) {
        return new MatchingConstraint(Type.APART, new LinkedHashSet<>(List.of(studentIds)));
    }
}
