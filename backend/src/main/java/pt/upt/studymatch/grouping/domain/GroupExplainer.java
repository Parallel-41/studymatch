package pt.upt.studymatch.grouping.domain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import pt.upt.studymatch.grouping.domain.GroupExplanation.AreaCoverage;
import pt.upt.studymatch.grouping.domain.GroupExplanation.Balance;
import pt.upt.studymatch.grouping.domain.GroupExplanation.MemberExplanation;

/**
 * Explains a {@link GroupAssignment} (brief §4, #108).
 *
 * <ul>
 *   <li>Per group: score (its coverage), best effective level per area, and whether its strength is
 *       above, below or close to the mean of all groups ({@link Balance}).</li>
 *   <li>Per member: the areas where they have the group's best level (ties count for everyone), or
 *       "balances the group" when they are not the best anywhere. A student without data is said to be
 *       a cold start, never given a level (R9). A student whose group was decided by a together or apart
 *       constraint gets "Placed by the teacher's constraint." (#115).</li>
 * </ul>
 *
 * <p>Uses the same {@link GroupScorer} as the matcher, so the numbers match the generation score.
 */
public class GroupExplainer {

    private final GroupScorer scorer;
    private final Map<String, String> areaNames;

    public GroupExplainer() {
        this(new GroupScorer(), Map.of());
    }

    /**
     * @param areaNames display name per area code (e.g. {@code PROG → Programming}); codes without a
     *                  name are shown as the code
     */
    public GroupExplainer(GroupScorer scorer, Map<String, String> areaNames) {
        this.scorer = Objects.requireNonNull(scorer, "scorer");
        this.areaNames = Map.copyOf(areaNames);
    }

    public List<GroupExplanation> explain(GroupAssignment assignment, List<MatchingCandidate> candidates) {
        return explain(assignment, candidates, List.of());
    }

    /** Same as {@link #explain(GroupAssignment, List)}, naming the students placed by a constraint. */
    public List<GroupExplanation> explain(
            GroupAssignment assignment, List<MatchingCandidate> candidates, List<MatchingConstraint> constraints) {
        Objects.requireNonNull(assignment, "assignment");
        ConstraintSet rules = ConstraintSet.of(constraints,
                candidates.stream().map(MatchingCandidate::studentId).toList());
        Map<Long, MatchingCandidate> byId = new HashMap<>();
        candidates.forEach(candidate -> byId.put(candidate.studentId(), candidate));

        List<List<MatchingCandidate>> groups = new ArrayList<>();
        for (MatchedGroup group : assignment.groups()) {
            List<MatchingCandidate> members = new ArrayList<>();
            for (Long id : group.studentIds()) {
                MatchingCandidate member = byId.get(id);
                if (member == null) {
                    throw new IllegalArgumentException("No candidate given for student " + id);
                }
                members.add(member);
            }
            groups.add(members);
        }

        double meanStrength = groups.stream().mapToDouble(scorer::strength).average().orElse(0);
        List<GroupExplanation> explanations = new ArrayList<>(groups.size());
        for (int i = 0; i < groups.size(); i++) {
            explanations.add(explainGroup(assignment.groups().get(i).number(), groups.get(i), meanStrength, rules));
        }
        return explanations;
    }

    private GroupExplanation explainGroup(
            int number, List<MatchingCandidate> members, double meanStrength, ConstraintSet rules) {
        List<AreaCoverage> areas = new ArrayList<>();
        for (String area : scorer.areaCodes()) {
            OptionalDouble best = members.stream()
                    .map(member -> member.effectiveLevel(area))
                    .filter(OptionalDouble::isPresent)
                    .mapToDouble(OptionalDouble::getAsDouble)
                    .max();
            areas.add(new AreaCoverage(area, best.isPresent() ? best.getAsDouble() : null));
        }

        double strength = scorer.strength(members);
        double gap = strength - meanStrength;
        Balance balance = Balance.of(gap);

        List<MemberExplanation> memberExplanations = members.stream()
                .map(member -> withConstraint(explainMember(member, areas), rules))
                .toList();

        return new GroupExplanation(number, scorer.coverage(members), areas, gap, balance,
                groupText(areas, strength, gap, balance), memberExplanations);
    }

    private MemberExplanation explainMember(MatchingCandidate member, List<AreaCoverage> areas) {
        if (!member.hasData()) {
            return new MemberExplanation(member.studentId(), List.of(),
                    "No data yet (cold start): placed to balance the groups.");
        }
        List<String> strongest = new ArrayList<>();
        List<String> described = new ArrayList<>();
        for (AreaCoverage area : areas) {
            OptionalDouble level = member.effectiveLevel(area.areaCode());
            if (area.hasData() && level.isPresent() && level.getAsDouble() == area.level()) {
                strongest.add(area.areaCode());
                described.add(name(area.areaCode()) + " (" + whole(level.getAsDouble()) + ")");
            }
        }
        String text = strongest.isEmpty()
                ? "Balances the group: overall level " + oneDecimal(member.overall().getAsDouble()) + "."
                : "Strongest in the group in " + join(described) + ".";
        return new MemberExplanation(member.studentId(), strongest, text);
    }

    private static MemberExplanation withConstraint(MemberExplanation explanation, ConstraintSet rules) {
        if (!rules.isConstrained(explanation.studentId())) {
            return explanation;
        }
        return new MemberExplanation(explanation.studentId(), explanation.strongestAreas(),
                explanation.text() + " Placed by the teacher's constraint.", true);
    }

    private String groupText(List<AreaCoverage> areas, double strength, double gap, Balance balance) {
        List<AreaCoverage> covered = areas.stream().filter(AreaCoverage::hasData).toList();
        List<String> missing = areas.stream()
                .filter(area -> !area.hasData())
                .map(area -> name(area.areaCode()))
                .toList();

        StringBuilder text = new StringBuilder("Covers ")
                .append(covered.size()).append(" of ").append(areas.size()).append(" areas");
        if (!missing.isEmpty()) {
            text.append(" (no data in ").append(join(missing)).append(')');
        }
        text.append('.');
        if (!covered.isEmpty()) {
            AreaCoverage top = covered.get(0);
            AreaCoverage low = covered.get(0);
            for (AreaCoverage area : covered) {
                if (area.level() > top.level()) {
                    top = area;
                }
                if (area.level() < low.level()) {
                    low = area;
                }
            }
            if (top.level().equals(low.level())) {
                text.append(" Best level ").append(whole(top.level())).append(" in every covered area.");
            } else {
                text.append(" Best area: ").append(name(top.areaCode())).append(' ').append(whole(top.level()))
                        .append("; weakest: ").append(name(low.areaCode())).append(' ').append(whole(low.level()))
                        .append('.');
            }
        }
        text.append(" Average level ").append(oneDecimal(strength)).append(", ")
                .append(switch (balance) {
                    case BALANCED -> "close to the other groups";
                    case ABOVE_AVERAGE -> oneDecimal(gap) + " above the average of the groups";
                    case BELOW_AVERAGE -> oneDecimal(-gap) + " below the average of the groups";
                })
                .append('.');
        return text.toString();
    }

    private String name(String areaCode) {
        return areaNames.getOrDefault(areaCode, areaCode);
    }

    private static String join(List<String> parts) {
        if (parts.size() == 1) {
            return parts.get(0);
        }
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }

    private static String whole(double value) {
        return String.format(Locale.ROOT, "%.0f", value);
    }

    private static String oneDecimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
