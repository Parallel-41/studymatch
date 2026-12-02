package pt.upt.studymatch.grouping.domain;

import java.util.List;
import java.util.Objects;

/**
 * Why a group looks the way it does (brief §4, #108): its score, the best level per area, how it
 * compares with the other groups and, per member, what that student brings.
 *
 * <p>Built by {@link GroupExplainer}; the generation API (#110) stores and returns it.
 */
public record GroupExplanation(
        int number,
        double score,
        List<AreaCoverage> areas,
        double strengthGap,
        Balance balance,
        String text,
        List<MemberExplanation> members) {

    public GroupExplanation {
        Objects.requireNonNull(balance, "balance");
        Objects.requireNonNull(text, "text");
        areas = List.copyOf(areas);
        members = List.copyOf(members);
    }

    /** Best effective level of the group in one area; {@code null} when no member has data (R9). */
    public record AreaCoverage(String areaCode, Double level) {

        public AreaCoverage {
            Objects.requireNonNull(areaCode, "areaCode");
        }

        public boolean hasData() {
            return level != null;
        }
    }

    /**
     * What one member brings: the areas where they are the group's best, or that they balance it, and
     * whether a teacher's constraint decided their group (#115).
     */
    public record MemberExplanation(
            long studentId, List<String> strongestAreas, String text, boolean placedByConstraint) {

        public MemberExplanation {
            Objects.requireNonNull(text, "text");
            strongestAreas = List.copyOf(strongestAreas);
        }

        public MemberExplanation(long studentId, List<String> strongestAreas, String text) {
            this(studentId, strongestAreas, text, false);
        }
    }

    /** Group strength compared with the mean of all groups, with a tolerance of {@value #TOLERANCE} points. */
    public enum Balance {
        BALANCED,
        ABOVE_AVERAGE,
        BELOW_AVERAGE;

        public static final double TOLERANCE = 5.0;

        public static Balance of(double strengthGap) {
            if (strengthGap > TOLERANCE) {
                return ABOVE_AVERAGE;
            }
            if (strengthGap < -TOLERANCE) {
                return BELOW_AVERAGE;
            }
            return BALANCED;
        }
    }
}
