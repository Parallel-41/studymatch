package pt.upt.studymatch.grouping.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Persisted teacher constraint (TOGETHER or APART) attached to a grouping context (ADR-0004, D3). */
@Entity
@Table(name = "grouping_constraint")
public class GroupingConstraint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "context_id", nullable = false)
    private Long contextId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MatchingConstraint.Type type;

    @ElementCollection
    @CollectionTable(name = "grouping_constraint_student", joinColumns = @JoinColumn(name = "constraint_id"))
    @Column(name = "student_id", nullable = false)
    private Set<Long> studentIds = new HashSet<>();

    protected GroupingConstraint() {
        // Required by JPA.
    }

    public GroupingConstraint(Long contextId, MatchingConstraint constraint) {
        this.contextId = Objects.requireNonNull(contextId, "contextId is required.");
        Objects.requireNonNull(constraint, "constraint is required.");
        this.type = constraint.type();
        this.studentIds = new HashSet<>(constraint.studentIds());
    }

    public MatchingConstraint toDomain() {
        return new MatchingConstraint(type, studentIds);
    }

    public Long getId() {
        return id;
    }

    public Long getContextId() {
        return contextId;
    }

    public MatchingConstraint.Type getType() {
        return type;
    }

    /** Student ids in ascending order, so API responses are stable. */
    public List<Long> getStudentIds() {
        return studentIds.stream().sorted().toList();
    }
}
