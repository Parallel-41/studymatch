package pt.upt.studymatch.grouping.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Forms complementary groups that are balanced between each other (ADR-0004, D1).
 *
 * <ol>
 *   <li>Sizes come from the {@link GroupSizePlanner} (D2).</li>
 *   <li>Teacher constraints (D3, #115): together blocks and students with an apart rule are placed first,
 *       with backtracking, so every block shares a group and no apart pair does.</li>
 *   <li>Seeding: the other students sorted by overall effective level are dealt in a serpentine order
 *       (1→n, n→1), so every group gets strong and weaker students.</li>
 *   <li>Local search: two students of different groups are swapped whenever the score improves and no
 *       constraint breaks (block members never move); it stops after a pass without improvement, at most
 *       {@value #MAX_PASSES} passes. Only the two groups involved are recomputed.</li>
 * </ol>
 *
 * <p>Ties and the order in which swaps are tried come from a {@link Random} built from the seed, so the
 * same students and seed always give the same groups. No Spring and no database: the caller loads the profiles.
 */
public class GroupMatcher {

    public static final int MAX_PASSES = 50;

    /** Smaller gains are rounding noise and would make the search loop forever. */
    private static final double MIN_GAIN = 1e-9;

    /** Upper bound for the backtracking over constrained students; real classes need a few hundred steps. */
    static final int MAX_PLACEMENT_STEPS = 100_000;

    /** Students without any data are dealt last; this is only an order, never a level (R9). */
    private static final Comparator<MatchingCandidate> STRONGEST_FIRST =
            Comparator.comparingDouble((MatchingCandidate candidate) -> candidate.overall().orElse(-1)).reversed();

    private final GroupSizePlanner planner;
    private final GroupScorer scorer;

    public GroupMatcher() {
        this(new GroupSizePlanner(), new GroupScorer());
    }

    public GroupMatcher(GroupSizePlanner planner, GroupScorer scorer) {
        this.planner = Objects.requireNonNull(planner, "planner");
        this.scorer = Objects.requireNonNull(scorer, "scorer");
    }

    public GroupAssignment match(List<MatchingCandidate> candidates, long seed) {
        return match(candidates, List.of(), seed);
    }

    /**
     * @throws UnsatisfiableConstraintsException when the constraints cannot all hold (422 in #110)
     */
    public GroupAssignment match(List<MatchingCandidate> candidates, List<MatchingConstraint> constraints, long seed) {
        Objects.requireNonNull(candidates, "candidates");
        Objects.requireNonNull(constraints, "constraints");
        requireDistinctStudents(candidates);
        GroupPlan plan = planner.plan(candidates.size());
        ConstraintSet rules = ConstraintSet.of(constraints,
                candidates.stream().map(MatchingCandidate::studentId).toList());
        rules.checkSizes(plan.sizes());
        Random random = new Random(seed);

        List<List<MatchingCandidate>> groups = seed(candidates, plan.sizes(), rules, random);
        improve(groups, rules, random);
        if (!rules.isSatisfiedBy(ids(groups))) {
            throw new IllegalStateException("The matcher broke a constraint; this is a bug");
        }
        return toAssignment(groups, seed, plan.warning());
    }

    List<List<MatchingCandidate>> seed(List<MatchingCandidate> candidates, List<Integer> sizes, Random random) {
        return seed(candidates, sizes, ConstraintSet.NONE, random);
    }

    /** Constrained students first, then serpentine dealing of the others, strongest first. */
    List<List<MatchingCandidate>> seed(
            List<MatchingCandidate> candidates, List<Integer> sizes, ConstraintSet rules, Random random) {
        int count = sizes.size();
        List<List<MatchingCandidate>> groups = new ArrayList<>(count);
        sizes.forEach(size -> groups.add(new ArrayList<>(size)));
        if (!rules.isEmpty()) {
            placeConstrained(candidates, sizes, rules, random, groups);
        }

        List<MatchingCandidate> order = new ArrayList<>(candidates.stream()
                .filter(candidate -> !rules.isConstrained(candidate.studentId()))
                .toList());
        Collections.shuffle(order, random);
        order.sort(STRONGEST_FIRST);

        int turn = 0;
        for (MatchingCandidate candidate : order) {
            int group;
            do {
                int round = turn / count;
                int offset = turn % count;
                group = round % 2 == 0 ? offset : count - 1 - offset;
                turn++;
            } while (groups.get(group).size() == sizes.get(group));
            groups.get(group).add(candidate);
        }
        return groups;
    }

    /** Places every together block and every student with an apart rule; backtracks when stuck. */
    private void placeConstrained(List<MatchingCandidate> candidates, List<Integer> sizes, ConstraintSet rules,
            Random random, List<List<MatchingCandidate>> groups) {
        Map<Long, MatchingCandidate> byId = candidates.stream()
                .collect(Collectors.toMap(MatchingCandidate::studentId, Function.identity()));
        List<List<MatchingCandidate>> units = new ArrayList<>();
        rules.blocks().forEach(block -> units.add(block.stream().map(byId::get).toList()));
        candidates.stream()
                .filter(candidate -> rules.isConstrained(candidate.studentId()))
                .filter(candidate -> !rules.isLocked(candidate.studentId()))
                .forEach(candidate -> units.add(List.of(candidate)));

        Collections.shuffle(units, random);
        units.sort(Comparator.comparingInt((List<MatchingCandidate> unit) -> unit.size())
                .thenComparingInt(unit -> unit.stream().mapToInt(m -> rules.apartFrom(m.studentId()).size()).sum())
                .reversed());
        if (!place(units, 0, groups, sizes, rules, new int[1])) {
            throw new UnsatisfiableConstraintsException(
                    "The together and apart constraints cannot all fit in groups of sizes " + sizes);
        }
    }

    private static boolean place(List<List<MatchingCandidate>> units, int index, List<List<MatchingCandidate>> groups,
            List<Integer> sizes, ConstraintSet rules, int[] steps) {
        if (index == units.size()) {
            return true;
        }
        if (++steps[0] > MAX_PLACEMENT_STEPS) {
            throw new UnsatisfiableConstraintsException(
                    "The constraints are too complex to place; remove some and generate again");
        }
        List<MatchingCandidate> unit = units.get(index);
        List<Integer> order = new ArrayList<>();
        for (int g = 0; g < groups.size(); g++) {
            order.add(g);
        }
        order.sort(Comparator.comparingInt((Integer g) -> sizes.get(g) - groups.get(g).size()).reversed());
        for (int g : order) {
            List<MatchingCandidate> group = groups.get(g);
            List<Long> members = group.stream().map(MatchingCandidate::studentId).toList();
            boolean fits = sizes.get(g) - group.size() >= unit.size()
                    && unit.stream().allMatch(student -> rules.canJoin(student.studentId(), members));
            if (fits) {
                group.addAll(unit);
                if (place(units, index + 1, groups, sizes, rules, steps)) {
                    return true;
                }
                group.subList(group.size() - unit.size(), group.size()).clear();
            }
        }
        return false;
    }

    int improve(List<List<MatchingCandidate>> groups, Random random) {
        return improve(groups, ConstraintSet.NONE, random);
    }

    /**
     * Swaps students between groups, in place, while the score improves and no constraint breaks.
     *
     * @return the number of passes made, at most {@link #MAX_PASSES}
     */
    int improve(List<List<MatchingCandidate>> groups, ConstraintSet rules, Random random) {
        int count = groups.size();
        double[] coverage = new double[count];
        double[] strength = new double[count];
        for (int g = 0; g < count; g++) {
            coverage[g] = scorer.coverage(groups.get(g));
            strength[g] = scorer.strength(groups.get(g));
        }
        double best = scorer.combine(coverage, strength);

        List<int[]> pairs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            for (int j = i + 1; j < count; j++) {
                pairs.add(new int[] {i, j});
            }
        }

        int passes = 0;
        boolean improved = true;
        while (improved && passes < MAX_PASSES) {
            improved = false;
            passes++;
            Collections.shuffle(pairs, random);
            for (int[] pair : pairs) {
                int i = pair[0];
                int j = pair[1];
                List<MatchingCandidate> first = groups.get(i);
                List<MatchingCandidate> second = groups.get(j);
                for (int a = 0; a < first.size(); a++) {
                    for (int b = 0; b < second.size(); b++) {
                        if (!canSwap(first, a, second, b, rules)) {
                            continue;
                        }
                        double[] before = {coverage[i], strength[i], coverage[j], strength[j]};
                        swap(first, a, second, b);
                        coverage[i] = scorer.coverage(first);
                        strength[i] = scorer.strength(first);
                        coverage[j] = scorer.coverage(second);
                        strength[j] = scorer.strength(second);

                        double score = scorer.combine(coverage, strength);
                        if (score > best + MIN_GAIN) {
                            best = score;
                            improved = true;
                        } else {
                            swap(first, a, second, b);
                            coverage[i] = before[0];
                            strength[i] = before[1];
                            coverage[j] = before[2];
                            strength[j] = before[3];
                        }
                    }
                }
            }
        }
        return passes;
    }

    private static boolean canSwap(
            List<MatchingCandidate> first, int a, List<MatchingCandidate> second, int b, ConstraintSet rules) {
        if (rules.isEmpty()) {
            return true;
        }
        long idA = first.get(a).studentId();
        long idB = second.get(b).studentId();
        if (rules.isLocked(idA) || rules.isLocked(idB)) {
            return false;
        }
        return joinsWithout(idA, second, b, rules) && joinsWithout(idB, first, a, rules);
    }

    /** True when the student can enter the group in place of the member at {@code leaving}. */
    private static boolean joinsWithout(
            long studentId, List<MatchingCandidate> group, int leaving, ConstraintSet rules) {
        Set<Long> apart = rules.apartFrom(studentId);
        for (int i = 0; i < group.size() && !apart.isEmpty(); i++) {
            if (i != leaving && apart.contains(group.get(i).studentId())) {
                return false;
            }
        }
        return true;
    }

    private static List<List<Long>> ids(List<List<MatchingCandidate>> groups) {
        return groups.stream().map(group -> group.stream().map(MatchingCandidate::studentId).toList()).toList();
    }

    private static void swap(List<MatchingCandidate> first, int a, List<MatchingCandidate> second, int b) {
        MatchingCandidate moved = first.get(a);
        first.set(a, second.get(b));
        second.set(b, moved);
    }

    GroupAssignment toAssignment(List<List<MatchingCandidate>> groups, long seed, Optional<String> warning) {
        List<MatchedGroup> matched = new ArrayList<>(groups.size());
        for (int i = 0; i < groups.size(); i++) {
            List<MatchingCandidate> members = groups.get(i);
            List<Long> ids = members.stream().map(MatchingCandidate::studentId).toList();
            matched.add(new MatchedGroup(i + 1, ids, scorer.coverage(members)));
        }
        return new GroupAssignment(matched, scorer.score(groups), seed, warning);
    }

    private static void requireDistinctStudents(List<MatchingCandidate> candidates) {
        Set<Long> seen = new HashSet<>();
        for (MatchingCandidate candidate : candidates) {
            Objects.requireNonNull(candidate, "candidate");
            if (!seen.add(candidate.studentId())) {
                throw new IllegalArgumentException("Student " + candidate.studentId() + " appears more than once");
            }
        }
    }
}
