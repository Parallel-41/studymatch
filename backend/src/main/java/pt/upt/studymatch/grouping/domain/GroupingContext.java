package pt.upt.studymatch.grouping.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pt.upt.studymatch.academic.domain.CourseUnit;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** An academic activity (project, assignment...) for which groups are generated, with its eligible students. */
@Entity
@Table(name = "grouping_context")
public class GroupingContext {

    public static final int NAME_MAX_LENGTH = 120;
    public static final int DESCRIPTION_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Column(length = DESCRIPTION_MAX_LENGTH)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_unit_id")
    private CourseUnit courseUnit;

    @Column(name = "owner_account_id", nullable = false)
    private Long ownerAccountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private GroupingContextStatus status = GroupingContextStatus.DRAFT;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "min_group_size", nullable = false)
    private int minGroupSize = GroupSizePlanner.MIN_GROUP_SIZE;

    @Column(name = "max_group_size", nullable = false)
    private int maxGroupSize = GroupSizePlanner.MAX_GROUP_SIZE;

    @Column(name = "coverage_weight", nullable = false)
    private double coverageWeight = GroupScorer.COVERAGE_WEIGHT;

    @Column(name = "balance_weight", nullable = false)
    private double balanceWeight = GroupScorer.SPREAD_WEIGHT;

    @ElementCollection
    @CollectionTable(name = "grouping_participant", joinColumns = @JoinColumn(name = "context_id"))
    @Column(name = "student_id", nullable = false)
    private Set<Long> studentIds = new HashSet<>();

    protected GroupingContext() {
        // Required by JPA.
    }

    public GroupingContext(
        String name,
        String description,
        CourseUnit courseUnit,
        Long ownerAccountId,
        Clock clock
    ) {
        validateName(name);
        validateDescription(description);
        this.name = name;
        this.description = description;
        this.courseUnit = courseUnit;
        this.ownerAccountId = Objects.requireNonNull(ownerAccountId, "ownerAccountId is required.");
        this.status = GroupingContextStatus.DRAFT;
        this.createdAt = Instant.now(clock);
    }

    /** Participants and constraints can only be changed while the context is in DRAFT. */
    public void ensureEditable() {
        if (status != GroupingContextStatus.DRAFT) {
            throw new InvalidContextStateException(
                "Context cannot be modified while in " + status + " state; reopen it to DRAFT first."
            );
        }
    }

    /** Group generation is allowed in DRAFT and READY, but never once PUBLISHED or CLOSED. */
    public void ensureCanGenerate() {
        if (status != GroupingContextStatus.DRAFT && status != GroupingContextStatus.READY) {
            throw new InvalidContextStateException(
                "Groups cannot be generated while context is in " + status + " state."
            );
        }
    }

    public void markReady() {
        if (status != GroupingContextStatus.DRAFT) {
            throw new InvalidContextStateException(
                "Only a DRAFT context can be marked READY (current: " + status + ")."
            );
        }
        this.status = GroupingContextStatus.READY;
    }

    public void reopen() {
        if (status != GroupingContextStatus.READY) {
            throw new InvalidContextStateException(
                "Only a READY context can be reopened to DRAFT (current: " + status + ")."
            );
        }
        this.status = GroupingContextStatus.DRAFT;
    }

    public void publish() {
        if (status != GroupingContextStatus.READY) {
            throw new InvalidContextStateException(
                "Only a READY context can be published (current: " + status + ")."
            );
        }
        this.status = GroupingContextStatus.PUBLISHED;
    }

    public void unpublish() {
        if (status != GroupingContextStatus.PUBLISHED) {
            throw new InvalidContextStateException(
                "Only a PUBLISHED context can be unpublished to READY (current: " + status + ")."
            );
        }
        this.status = GroupingContextStatus.READY;
    }

    public void close() {
        if (status != GroupingContextStatus.PUBLISHED) {
            throw new InvalidContextStateException(
                "Only a PUBLISHED context can be closed (current: " + status + ")."
            );
        }
        this.status = GroupingContextStatus.CLOSED;
    }

    /** Group sizes and score weights of this context (#189); only while groups can still be generated. */
    public void changeSettings(int minSize, int maxSize, double coverage, double balance) {
        ensureCanGenerate();
        // the constructors validate the values (400 through IllegalArgumentException)
        new GroupSizePlanner(minSize, maxSize);
        new GroupScorer(coverage, balance);
        this.minGroupSize = minSize;
        this.maxGroupSize = maxSize;
        this.coverageWeight = coverage;
        this.balanceWeight = balance;
    }

    public GroupSizePlanner planner() {
        return new GroupSizePlanner(minGroupSize, maxGroupSize);
    }

    public GroupScorer scorer() {
        return new GroupScorer(coverageWeight, balanceWeight);
    }

    public boolean isOwnedBy(Long accountId) {
        return ownerAccountId != null && ownerAccountId.equals(accountId);
    }

    /** Replaces the eligible students; the same student cannot appear twice (brief §3.1). */
    public void replaceParticipants(List<Long> newStudentIds) {
        ensureEditable();
        if (newStudentIds == null) {
            throw new IllegalArgumentException("studentIds is required.");
        }
        Set<Long> unique = new HashSet<>();
        for (Long studentId : newStudentIds) {
            if (studentId == null) {
                throw new IllegalArgumentException("studentIds must not contain null.");
            }
            if (!unique.add(studentId)) {
                throw new IllegalArgumentException("Student " + studentId + " appears more than once.");
            }
        }
        studentIds.clear();
        studentIds.addAll(unique);
    }

    private static void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required.");
        }
        if (name.length() > NAME_MAX_LENGTH) {
            throw new IllegalArgumentException("name must not exceed " + NAME_MAX_LENGTH + " characters.");
        }
    }

    private static void validateDescription(String description) {
        if (description != null && description.length() > DESCRIPTION_MAX_LENGTH) {
            throw new IllegalArgumentException(
                "description must not exceed " + DESCRIPTION_MAX_LENGTH + " characters."
            );
        }
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public CourseUnit getCourseUnit() {
        return courseUnit;
    }

    public Long getOwnerAccountId() {
        return ownerAccountId;
    }

    public GroupingContextStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public int getMinGroupSize() {
        return minGroupSize;
    }

    public int getMaxGroupSize() {
        return maxGroupSize;
    }

    public double getCoverageWeight() {
        return coverageWeight;
    }

    public double getBalanceWeight() {
        return balanceWeight;
    }

    /** Participant ids in ascending order, so API responses are stable. */
    public List<Long> getStudentIds() {
        return studentIds.stream().sorted().toList();
    }
}
