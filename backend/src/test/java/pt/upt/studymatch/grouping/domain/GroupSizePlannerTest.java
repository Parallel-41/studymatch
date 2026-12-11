package pt.upt.studymatch.grouping.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GroupSizePlannerTest {

    private final GroupSizePlanner planner = new GroupSizePlanner();

    private static List<Integer> sizes(String split) {
        return Arrays.stream(split.split("\\+")).map(Integer::valueOf).toList();
    }

    enum Outcome { FOUR_OR_FIVE, CLOSEST_SPLIT_WITH_WARNING, NOT_ENOUGH_STUDENTS }

    /**
     * ADR-0004 D2 as one table: every class size from 0 to 30, plus a large class.
     *
     * <p>Equivalence partitions: not enough students (0–3, rejected with 422); a split into 4s and 5s
     * exists (4–5, 8–10, 12 and more); no such split exists (6, 7, 11: closest split with a warning).
     * Boundary values: 3/4 (smallest group), 5/6 (a second group starts), 7/8 and 10/11/12 (around the
     * sizes without a 4/5 split), and each multiple of 5 with the size after it (a new group starts).
     * Negative sizes are a separate, invalid partition: {@link #rejectsANegativeNumberOfStudents()}.
     */
    @ParameterizedTest(name = "{0} students -> {1} groups {2} ({3})")
    @CsvSource(delimiter = '|', textBlock = """
            # students | groups | sizes                 | outcome
            # 0–3: fewer than the smallest group -> 422, nothing planned
               0       | 0      | -                     | NOT_ENOUGH_STUDENTS
               1       | 0      | -                     | NOT_ENOUGH_STUDENTS
               2       | 0      | -                     | NOT_ENOUGH_STUDENTS
               3       | 0      | -                     | NOT_ENOUGH_STUDENTS
            # 4–5: one group
               4       | 1      | 4                     | FOUR_OR_FIVE
               5       | 1      | 5                     | FOUR_OR_FIVE
            # 6–7: two groups, no split into 4s and 5s -> closest split with a warning
               6       | 2      | 3+3                   | CLOSEST_SPLIT_WITH_WARNING
               7       | 2      | 4+3                   | CLOSEST_SPLIT_WITH_WARNING
            # 8–10: two groups of 4 or 5
               8       | 2      | 4+4                   | FOUR_OR_FIVE
               9       | 2      | 5+4                   | FOUR_OR_FIVE
              10       | 2      | 5+5                   | FOUR_OR_FIVE
            # 11: three groups, no split into 4s and 5s -> closest split with a warning
              11       | 3      | 4+4+3                 | CLOSEST_SPLIT_WITH_WARNING
            # 12 and more: a split into 4s and 5s always exists, larger groups first
              12       | 3      | 4+4+4                 | FOUR_OR_FIVE
              13       | 3      | 5+4+4                 | FOUR_OR_FIVE
              14       | 3      | 5+5+4                 | FOUR_OR_FIVE
              15       | 3      | 5+5+5                 | FOUR_OR_FIVE
              16       | 4      | 4+4+4+4               | FOUR_OR_FIVE
              17       | 4      | 5+4+4+4               | FOUR_OR_FIVE
              18       | 4      | 5+5+4+4               | FOUR_OR_FIVE
              19       | 4      | 5+5+5+4               | FOUR_OR_FIVE
              20       | 4      | 5+5+5+5               | FOUR_OR_FIVE
              21       | 5      | 5+4+4+4+4             | FOUR_OR_FIVE
              22       | 5      | 5+5+4+4+4             | FOUR_OR_FIVE
              23       | 5      | 5+5+5+4+4             | FOUR_OR_FIVE
              24       | 5      | 5+5+5+5+4             | FOUR_OR_FIVE
              25       | 5      | 5+5+5+5+5             | FOUR_OR_FIVE
              26       | 6      | 5+5+4+4+4+4           | FOUR_OR_FIVE
              27       | 6      | 5+5+5+4+4+4           | FOUR_OR_FIVE
              28       | 6      | 5+5+5+5+4+4           | FOUR_OR_FIVE
              29       | 6      | 5+5+5+5+5+4           | FOUR_OR_FIVE
              30       | 6      | 5+5+5+5+5+5           | FOUR_OR_FIVE
            # a large class
             100       | 20     | 5+5+5+5+5+5+5+5+5+5+5+5+5+5+5+5+5+5+5+5 | FOUR_OR_FIVE
            """)
    void plansTheGroupSizesOfAdr0004(int students, int groups, String split, Outcome outcome) {
        if (outcome == Outcome.NOT_ENOUGH_STUDENTS) {
            // mapped to 422 by GlobalExceptionHandler
            assertThatThrownBy(() -> planner.plan(students))
                    .isInstanceOf(NotEnoughStudentsException.class)
                    .hasMessageContaining("At least 4 students");
            return;
        }

        GroupPlan plan = planner.plan(students);

        assertThat(plan.groupCount()).isEqualTo(groups);
        assertThat(plan.sizes()).isEqualTo(sizes(split));
        if (outcome == Outcome.CLOSEST_SPLIT_WITH_WARNING) {
            assertThat(plan.warning()).hasValueSatisfying(warning -> assertThat(warning)
                    .contains(String.valueOf(students))
                    .contains(split));
        } else {
            assertThat(plan.warning()).isEmpty();
        }
    }

    @Test
    void rejectsANegativeNumberOfStudents() {
        assertThatThrownBy(() -> planner.plan(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void everyStudentIsPlacedOnceAndSizesDifferByAtMostOne() {
        IntStream.rangeClosed(4, 300).forEach(students -> {
            GroupPlan plan = planner.plan(students);
            int smallest = plan.sizes().stream().mapToInt(Integer::intValue).min().orElseThrow();
            int largest = plan.sizes().stream().mapToInt(Integer::intValue).max().orElseThrow();

            assertThat(plan.studentCount()).as("students placed for n=%d", students).isEqualTo(students);
            assertThat(largest - smallest).as("size spread for n=%d", students).isLessThanOrEqualTo(1);
            assertThat(plan.groupCount()).as("groups for n=%d", students).isEqualTo((students + 4) / 5);
        });
    }

    @Test
    void onlySixSevenAndElevenNeedAWarning() {
        List<Integer> withWarning = IntStream.rangeClosed(4, 300)
                .filter(students -> planner.plan(students).hasWarning())
                .boxed()
                .toList();

        assertThat(withWarning).containsExactly(6, 7, 11);
    }

    @Test
    void groupsWithoutAWarningAlwaysHaveFourOrFiveStudents() {
        IntStream.rangeClosed(4, 300)
                .mapToObj(planner::plan)
                .filter(plan -> !plan.hasWarning())
                .forEach(plan -> assertThat(plan.sizes()).allMatch(size -> size == 4 || size == 5));
    }

    @Test
    void aPlanNeedsAnOptionalWarningNeverNull() {
        assertThat(new GroupPlan(List.of(4, 4), Optional.empty()).hasWarning()).isFalse();
        assertThatThrownBy(() -> new GroupPlan(List.of(4, 4), null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Optional.empty()");
    }

    @Test
    void usesTheSizesOfAContext() {
        GroupSizePlanner threeToFour = new GroupSizePlanner(3, 4);

        assertThat(threeToFour.plan(10).sizes()).containsExactly(4, 3, 3);
        assertThat(threeToFour.plan(10).warning()).isEmpty();
        assertThat(threeToFour.plan(5).warning()).contains(
                "No split into groups of 3 or 4 exists for 5 students; using the closest split 3+2.");
        assertThatThrownBy(() -> threeToFour.plan(2)).isInstanceOf(NotEnoughStudentsException.class);
    }

    @Test
    void rejectsImpossibleSizes() {
        assertThatThrownBy(() -> new GroupSizePlanner(1, 4)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GroupSizePlanner(5, 4)).isInstanceOf(IllegalArgumentException.class);
    }
}
