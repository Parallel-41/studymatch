package pt.upt.studymatch.grouping.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pt.upt.studymatch.grouping.domain.GroupMatcherTest.students;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.apart;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.together;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GroupMatcherConstraintsTest {

    private final GroupMatcher matcher = new GroupMatcher();
    private final List<MatchingCandidate> classOf23 = students(23, 1);

    private static int groupOf(GroupAssignment assignment, long studentId) {
        return assignment.groups().stream()
                .filter(group -> group.studentIds().contains(studentId))
                .findFirst().orElseThrow().number();
    }

    private static void assertValid(GroupAssignment assignment, List<MatchingConstraint> constraints, int students) {
        assertThat(assignment.studentIds()).hasSize(students).doesNotHaveDuplicates();
        assertThat(assignment.sizes()).isEqualTo(new GroupSizePlanner().plan(students).sizes());
        List<List<Long>> groups = assignment.groups().stream().map(MatchedGroup::studentIds).toList();
        List<Long> ids = assignment.studentIds();
        assertThat(ConstraintSet.of(constraints, ids).isSatisfiedBy(groups)).isTrue();
    }

    @ParameterizedTest(name = "seed {0}")
    @ValueSource(longs = {1, 2, 3, 42, 2026})
    void togetherAloneKeepsTheBlockInOneGroup(long seed) {
        List<MatchingConstraint> constraints = List.of(together(1L, 2L, 3L));

        GroupAssignment assignment = matcher.match(classOf23, constraints, seed);

        assertValid(assignment, constraints, 23);
        assertThat(groupOf(assignment, 2)).isEqualTo(groupOf(assignment, 1));
        assertThat(groupOf(assignment, 3)).isEqualTo(groupOf(assignment, 1));
    }

    @ParameterizedTest(name = "seed {0}")
    @ValueSource(longs = {1, 2, 3, 42, 2026})
    void apartAloneSpreadsTheStudentsOverDifferentGroups(long seed) {
        List<MatchingConstraint> constraints = List.of(apart(1L, 2L, 3L, 4L, 5L));

        GroupAssignment assignment = matcher.match(classOf23, constraints, seed);

        assertValid(assignment, constraints, 23);
        List<Integer> groupsOfApart = List.of(1L, 2L, 3L, 4L, 5L).stream().map(id -> groupOf(assignment, id)).toList();
        assertThat(groupsOfApart).doesNotHaveDuplicates();
    }

    @ParameterizedTest(name = "seed {0}")
    @ValueSource(longs = {1, 2, 3, 42, 2026})
    void togetherAndApartTogetherAreAllRespected(long seed) {
        List<MatchingConstraint> constraints = List.of(
                together(1L, 2L), together(3L, 4L, 5L), together(5L, 6L),
                apart(1L, 3L), apart(7L, 8L, 9L), apart(2L, 10L));

        GroupAssignment assignment = matcher.match(classOf23, constraints, seed);

        assertValid(assignment, constraints, 23);
        assertThat(groupOf(assignment, 6)).isEqualTo(groupOf(assignment, 3));
        assertThat(groupOf(assignment, 1)).isNotEqualTo(groupOf(assignment, 3));
    }

    @Test
    void aBlockOfFiveFillsAGroupOfFive() {
        List<MatchingConstraint> constraints = List.of(together(1L, 2L, 3L, 4L, 5L));

        GroupAssignment assignment = matcher.match(classOf23, constraints, 7);

        MatchedGroup group = assignment.groups().get(groupOf(assignment, 1) - 1);
        assertThat(group.studentIds()).containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L);
    }

    @Test
    void sameStudentsConstraintsAndSeedGiveTheSameGroups() {
        List<MatchingConstraint> constraints = List.of(together(1L, 2L), apart(3L, 4L));

        assertThat(matcher.match(classOf23, constraints, 99)).isEqualTo(matcher.match(classOf23, constraints, 99));
    }

    @Test
    void withoutConstraintsTheResultIsUnchanged() {
        assertThat(matcher.match(classOf23, List.of(), 42)).isEqualTo(matcher.match(classOf23, 42));
    }

    @Test
    void localSearchStillImprovesAndNeverBreaksAConstraint() {
        List<MatchingConstraint> constraints = List.of(together(1L, 2L, 3L), apart(4L, 5L, 6L));
        List<Long> ids = classOf23.stream().map(MatchingCandidate::studentId).toList();
        ConstraintSet rules = ConstraintSet.of(constraints, ids);
        List<List<MatchingCandidate>> groups = matcher.seed(classOf23, List.of(5, 5, 5, 4, 4), rules, new Random(4));
        GroupScorer scorer = new GroupScorer();
        double seeded = scorer.score(groups);

        matcher.improve(groups, rules, new Random(4));

        assertThat(scorer.score(groups)).isGreaterThanOrEqualTo(seeded);
        assertThat(rules.isSatisfiedBy(groups.stream()
                .map(group -> group.stream().map(MatchingCandidate::studentId).toList()).toList())).isTrue();
    }

    @Test
    void moreApartStudentsThanGroupsIsUnsatisfiable() {
        // 8 students -> 2 groups
        assertThatThrownBy(() -> matcher.match(students(8, 1), List.of(apart(1L, 2L, 3L)), 1))
                .isInstanceOf(UnsatisfiableConstraintsException.class)
                .hasMessageContaining("needs 3 groups; there are only 2");
    }

    @Test
    void aBlockLargerThanTheClosestSplitIsUnsatisfiable() {
        // 6 students -> 3 + 3 with a warning (D2)
        assertThatThrownBy(() -> matcher.match(students(6, 1), List.of(together(1L, 2L, 3L, 4L)), 1))
                .isInstanceOf(UnsatisfiableConstraintsException.class)
                .hasMessageContaining("largest group has 3 places");
    }

    @Test
    void blocksThatCannotBePackedAreUnsatisfiable() {
        // 9 students -> 5 + 4: three blocks of 3 need 3 + 3 in one group
        List<MatchingConstraint> constraints =
                List.of(together(1L, 2L, 3L), together(4L, 5L, 6L), together(7L, 8L, 9L));

        assertThatThrownBy(() -> matcher.match(students(9, 1), constraints, 1))
                .isInstanceOf(UnsatisfiableConstraintsException.class)
                .hasMessage("The together and apart constraints cannot all fit in groups of sizes [5, 4]");
    }

    @Test
    void blocksThatMustAllBeApartNeedEnoughGroups() {
        // 8 students -> 2 groups, but three blocks are pairwise apart
        List<MatchingConstraint> constraints = List.of(
                together(1L, 2L), together(3L, 4L), together(5L, 6L),
                apart(1L, 3L), apart(1L, 5L), apart(3L, 5L));

        assertThatThrownBy(() -> matcher.match(students(8, 1), constraints, 1))
                .isInstanceOf(UnsatisfiableConstraintsException.class)
                .hasMessageContaining("cannot all fit");
    }

    @Test
    void rejectsAConstraintOnAStudentWhoIsNotAParticipant() {
        assertThatThrownBy(() -> matcher.match(classOf23, List.of(together(1L, 99L)), 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Student 99");
    }
}
