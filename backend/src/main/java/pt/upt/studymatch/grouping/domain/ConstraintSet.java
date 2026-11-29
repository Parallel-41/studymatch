package pt.upt.studymatch.grouping.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import pt.upt.studymatch.grouping.domain.MatchingConstraint.Type;

/**
 * The teacher's constraints of one generation, ready for the matcher (ADR-0004, D3, #115).
 *
 * <ul>
 *   <li>Together constraints that share a student are merged into one block ({1,2} + {2,3} → {1,2,3}).</li>
 *   <li>Apart constraints become pairs: no two of their students may share a group.</li>
 *   <li>Contradictions and sets that cannot fit the planned sizes throw
 *       {@link UnsatisfiableConstraintsException} (422) before anything is generated.</li>
 * </ul>
 */
public final class ConstraintSet {

    public static final ConstraintSet NONE = new ConstraintSet(List.of(), Map.of(), List.of());

    private final List<Set<Long>> blocks;
    private final Map<Long, Set<Long>> blockOf = new HashMap<>();
    private final Map<Long, Set<Long>> apartFrom;
    private final List<Set<Long>> apartSets;

    private ConstraintSet(List<Set<Long>> blocks, Map<Long, Set<Long>> apartFrom, List<Set<Long>> apartSets) {
        this.blocks = List.copyOf(blocks);
        this.blocks.forEach(block -> block.forEach(id -> blockOf.put(id, block)));
        this.apartFrom = Map.copyOf(apartFrom);
        this.apartSets = List.copyOf(apartSets);
    }

    public static ConstraintSet of(List<MatchingConstraint> constraints, Collection<Long> participantIds) {
        requireParticipants(constraints, Set.copyOf(participantIds));
        Map<Long, Long> parent = linkTogether(constraints);
        List<Set<Long>> blocks = blocksOf(parent);

        Map<Long, Set<Long>> apartFrom = new HashMap<>();
        List<Set<Long>> apartSets = new ArrayList<>();
        for (MatchingConstraint constraint : ofType(constraints, Type.APART)) {
            Set<Long> ids = new TreeSet<>(constraint.studentIds());
            addApartPairs(ids, parent, apartFrom);
            apartSets.add(Collections.unmodifiableSet(ids));
        }
        apartFrom.replaceAll((id, others) -> Set.copyOf(others));
        return new ConstraintSet(blocks, apartFrom, apartSets);
    }

    /** Every student of every constraint must take part in the generation. */
    private static void requireParticipants(List<MatchingConstraint> constraints, Set<Long> participants) {
        for (MatchingConstraint constraint : constraints) {
            for (Long id : constraint.studentIds()) {
                if (!participants.contains(id)) {
                    throw new IllegalArgumentException(
                            "Student " + id + " in a " + constraint.type() + " constraint is not a participant");
                }
            }
        }
    }

    /** Union-find over the together constraints: students linked directly or through others share a root. */
    private static Map<Long, Long> linkTogether(List<MatchingConstraint> constraints) {
        Map<Long, Long> parent = new HashMap<>();
        for (MatchingConstraint constraint : ofType(constraints, Type.TOGETHER)) {
            Long first = constraint.studentIds().iterator().next();
            constraint.studentIds().forEach(id -> union(parent, first, id));
        }
        return parent;
    }

    /** One block per root, ordered by smallest student id; a block must still fit in one group. */
    private static List<Set<Long>> blocksOf(Map<Long, Long> parent) {
        Map<Long, Set<Long>> byRoot = new HashMap<>();
        parent.keySet().forEach(id -> byRoot.computeIfAbsent(find(parent, id), root -> new TreeSet<>()).add(id));
        List<Set<Long>> blocks = new ArrayList<>(byRoot.values().stream().map(Collections::unmodifiableSet).toList());
        blocks.sort(Comparator.comparing(block -> block.iterator().next()));
        for (Set<Long> block : blocks) {
            if (block.size() > MatchingConstraint.MAX_TOGETHER) {
                throw new UnsatisfiableConstraintsException("Students " + block + " are linked by together"
                        + " constraints and need a group of " + block.size() + "; groups have at most "
                        + MatchingConstraint.MAX_TOGETHER);
            }
        }
        return blocks;
    }

    /** Records every two students of one apart constraint as partners; none of them may share a block. */
    private static void addApartPairs(Set<Long> ids, Map<Long, Long> parent, Map<Long, Set<Long>> apartFrom) {
        for (Long a : ids) {
            for (Long b : ids) {
                if (a < b && sameBlock(parent, a, b)) {
                    throw new UnsatisfiableConstraintsException(
                            "Students " + a + " and " + b + " must be both together and apart");
                }
                if (!a.equals(b)) {
                    apartFrom.computeIfAbsent(a, key -> new HashSet<>()).add(b);
                }
            }
        }
    }

    private static boolean sameBlock(Map<Long, Long> parent, Long a, Long b) {
        return parent.containsKey(a) && parent.containsKey(b) && find(parent, a).equals(find(parent, b));
    }

    private static List<MatchingConstraint> ofType(List<MatchingConstraint> constraints, Type type) {
        return constraints.stream().filter(constraint -> constraint.type() == type).toList();
    }

    /** Checks what can be decided from the sizes alone; the matcher finds the actual placement. */
    public void checkSizes(List<Integer> sizes) {
        int largest = sizes.stream().mapToInt(Integer::intValue).max().orElse(0);
        for (Set<Long> apart : apartSets) {
            if (apart.size() > sizes.size()) {
                throw new UnsatisfiableConstraintsException("Students " + apart + " must be apart, which needs "
                        + apart.size() + " groups; there are only " + sizes.size());
            }
        }
        for (Set<Long> block : blocks) {
            if (block.size() > largest) {
                throw new UnsatisfiableConstraintsException("Students " + block + " must be together, but the"
                        + " largest group has " + largest + " places");
            }
        }
    }

    /** Merged together blocks, ordered by their smallest student id. */
    public List<Set<Long>> blocks() {
        return blocks;
    }

    /** A student in a together block is never moved alone. */
    public boolean isLocked(long studentId) {
        return blockOf.containsKey(studentId);
    }

    public boolean isConstrained(long studentId) {
        return isLocked(studentId) || apartFrom.containsKey(studentId);
    }

    public Set<Long> apartFrom(long studentId) {
        return apartFrom.getOrDefault(studentId, Set.of());
    }

    /** True when the student has no apart partner among these members. */
    public boolean canJoin(long studentId, Collection<Long> members) {
        Set<Long> others = apartFrom(studentId);
        return others.isEmpty() || members.stream().noneMatch(others::contains);
    }

    public boolean isSatisfiedBy(List<List<Long>> groups) {
        Map<Long, Integer> groupOf = new HashMap<>();
        for (int g = 0; g < groups.size(); g++) {
            for (Long id : groups.get(g)) {
                groupOf.put(id, g);
            }
        }
        for (Set<Long> block : blocks) {
            if (block.stream().map(groupOf::get).distinct().count() != 1) {
                return false;
            }
        }
        for (Map.Entry<Long, Set<Long>> entry : apartFrom.entrySet()) {
            Integer group = groupOf.get(entry.getKey());
            if (entry.getValue().stream().anyMatch(other -> group != null && group.equals(groupOf.get(other)))) {
                return false;
            }
        }
        return true;
    }

    public boolean isEmpty() {
        return blocks.isEmpty() && apartSets.isEmpty();
    }

    private static Long find(Map<Long, Long> parent, Long id) {
        Long root = id;
        while (parent.containsKey(root) && !parent.get(root).equals(root)) {
            root = parent.get(root);
        }
        return root;
    }

    private static void union(Map<Long, Long> parent, Long a, Long b) {
        parent.putIfAbsent(a, a);
        parent.putIfAbsent(b, b);
        Long rootA = find(parent, a);
        Long rootB = find(parent, b);
        if (!rootA.equals(rootB)) {
            parent.put(rootB, rootA);
        }
    }
}
