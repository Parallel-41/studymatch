package pt.upt.studymatch.grouping.domain;

import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Scores a set of groups (ADR-0004, D1): complementary inside each group, balanced between groups.
 *
 * <ul>
 *   <li>{@code coverage(g)}: mean over the areas of the best effective level in the group; an area where
 *       no member has data gives no coverage.</li>
 *   <li>{@code strength(g)}: mean overall effective level of the members with data.</li>
 *   <li>{@code spread}: standard deviation of the groups' strength.</li>
 *   <li>{@code score = 1 × mean coverage − 0.5 × spread}, on the 0–100 scale; a context can change both
 *       weights (#189).</li>
 * </ul>
 */
public class GroupScorer {

    public static final List<String> DEFAULT_AREAS = List.of("PROG", "DB", "WEB", "QUAL", "MATH", "SOFT");
    public static final double COVERAGE_WEIGHT = 1.0;
    public static final double SPREAD_WEIGHT = 0.5;

    private final List<String> areaCodes;
    private final double coverageWeight;
    private final double spreadWeight;

    public GroupScorer() {
        this(DEFAULT_AREAS);
    }

    public GroupScorer(List<String> areaCodes) {
        this(areaCodes, COVERAGE_WEIGHT, SPREAD_WEIGHT);
    }

    /** Weights of one context (#189): coverage in ]0, 1], balance (spread) in [0, 1]. */
    public GroupScorer(double coverageWeight, double spreadWeight) {
        this(DEFAULT_AREAS, coverageWeight, spreadWeight);
    }

    public GroupScorer(List<String> areaCodes, double coverageWeight, double spreadWeight) {
        Objects.requireNonNull(areaCodes, "areaCodes");
        if (areaCodes.isEmpty()) {
            throw new IllegalArgumentException("At least one competency area is needed");
        }
        if (!(coverageWeight > 0 && coverageWeight <= 1) || !(spreadWeight >= 0 && spreadWeight <= 1)) {
            throw new IllegalArgumentException("Weights need coverage in ]0, 1] and balance in [0, 1], got "
                    + coverageWeight + " and " + spreadWeight);
        }
        this.areaCodes = List.copyOf(areaCodes);
        this.coverageWeight = coverageWeight;
        this.spreadWeight = spreadWeight;
    }

    public List<String> areaCodes() {
        return areaCodes;
    }

    public double coverage(List<MatchingCandidate> group) {
        double total = 0;
        for (String area : areaCodes) {
            total += group.stream()
                    .map(member -> member.effectiveLevel(area))
                    .filter(OptionalDouble::isPresent)
                    .mapToDouble(OptionalDouble::getAsDouble)
                    .max()
                    .orElse(0);
        }
        return total / areaCodes.size();
    }

    public double strength(List<MatchingCandidate> group) {
        return group.stream()
                .map(MatchingCandidate::overall)
                .filter(OptionalDouble::isPresent)
                .mapToDouble(OptionalDouble::getAsDouble)
                .average()
                .orElse(0);
    }

    public double score(List<List<MatchingCandidate>> groups) {
        if (groups.isEmpty()) {
            throw new IllegalArgumentException("At least one group is needed");
        }
        double[] coverage = groups.stream().mapToDouble(this::coverage).toArray();
        double[] strength = groups.stream().mapToDouble(this::strength).toArray();
        return combine(coverage, strength);
    }

    /** Combines per-group values already computed, so a swap only recomputes the two groups involved. */
    double combine(double[] coverage, double[] strength) {
        return coverageWeight * mean(coverage) - spreadWeight * standardDeviation(strength);
    }

    /** Rounds to one decimal, as shown in the API. */
    public static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private static double mean(double[] values) {
        double sum = 0;
        for (double value : values) {
            sum += value;
        }
        return sum / values.length;
    }

    private static double standardDeviation(double[] values) {
        double mean = mean(values);
        double squares = 0;
        for (double value : values) {
            squares += (value - mean) * (value - mean);
        }
        return Math.sqrt(squares / values.length);
    }
}
