package pt.upt.studymatch.grouping.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * An editable copy of a generation (#192): the teacher moves students between groups and then accepts it.
 * Only the group of each student is kept here; the generation it came from stays unchanged.
 */
@Entity
@Table(name = "group_formation")
public class GroupFormation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "context_id", nullable = false)
    private Long contextId;

    @Column(name = "generation_id", nullable = false)
    private Long generationId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @ElementCollection
    @CollectionTable(name = "group_formation_member", joinColumns = @JoinColumn(name = "formation_id"))
    @MapKeyColumn(name = "student_id")
    @Column(name = "group_number", nullable = false)
    private Map<Long, Integer> groupOf = new HashMap<>();

    protected GroupFormation() {
        // Required by JPA.
    }

    public GroupFormation(GroupGeneration generation, Instant createdAt) {
        this.contextId = generation.getContextId();
        this.generationId = generation.getId();
        this.createdAt = createdAt;
        generation.getGroups().forEach(group ->
            group.getMembers().forEach(member -> groupOf.put(member.getStudentId(), group.getNumber())));
    }

    /**
     * Moves one student to another group. Neither group may end further outside the context's sizes (#189)
     * than the worse of the two was before (so 5+4 → 4+5 is fine, and so is 4+3 → 3+4 when 7 students cannot
     * fit in 4–5), and the teacher's constraints must still hold.
     */
    public void move(long studentId, int toGroup, ConstraintSet rules, int minSize, int maxSize) {
        if (isAccepted()) {
            throw new InvalidContextStateException("An accepted formation cannot be changed.");
        }
        Integer fromGroup = groupOf.get(studentId);
        if (fromGroup == null) {
            throw new InvalidMoveException("Student " + studentId + " is not in this formation.");
        }
        List<List<Long>> groups = groups();
        if (toGroup < 1 || toGroup > groups.size()) {
            throw new InvalidMoveException("Group " + toGroup + " does not exist; there are " + groups.size() + ".");
        }
        if (toGroup == fromGroup) {
            throw new InvalidMoveException("Student " + studentId + " is already in group " + toGroup + ".");
        }
        int fromSize = groups.get(fromGroup - 1).size() - 1;
        int toSize = groups.get(toGroup - 1).size() + 1;
        int worstBefore = Math.max(outOfRange(fromSize + 1, minSize, maxSize),
            outOfRange(toSize - 1, minSize, maxSize));
        if (Math.max(outOfRange(fromSize, minSize, maxSize), outOfRange(toSize, minSize, maxSize)) > worstBefore) {
            throw new InvalidMoveException("Groups must keep " + minSize + " to " + maxSize
                + " students; the move leaves group " + fromGroup + " with "
                + fromSize + " and group " + toGroup + " with " + toSize + ".");
        }
        // Only the moved student's rules: a constraint added after the generation must not block other moves.
        if (rules.isLocked(studentId) || !rules.canJoin(studentId, groups.get(toGroup - 1))) {
            throw new InvalidMoveException("The move breaks a together or apart constraint of the teacher.");
        }
        groupOf.put(studentId, toGroup);
    }

    /** How many students a group of this size is outside the range (0 inside it). */
    private static int outOfRange(int size, int minSize, int maxSize) {
        return Math.max(0, Math.max(minSize - size, size - maxSize));
    }

    public void accept(Instant when) {
        if (isAccepted()) {
            throw new InvalidContextStateException("This formation is already accepted.");
        }
        this.acceptedAt = when;
    }

    public boolean isAccepted() {
        return acceptedAt != null;
    }

    /** The group of a student in this formation, empty if the student is not in it. */
    public Optional<Integer> groupOf(long studentId) {
        return Optional.ofNullable(groupOf.get(studentId));
    }

    /** Student ids per group, group 1 first, each group in ascending id order. */
    public List<List<Long>> groups() {
        Map<Integer, List<Long>> byNumber = new TreeMap<>();
        new TreeMap<>(groupOf).forEach((student, group) ->
            byNumber.computeIfAbsent(group, key -> new ArrayList<>()).add(student));
        return new ArrayList<>(byNumber.values());
    }

    public Long getId() {
        return id;
    }

    public Long getContextId() {
        return contextId;
    }

    public Long getGenerationId() {
        return generationId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }
}
