package pt.upt.studymatch.grouping.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static pt.upt.studymatch.grouping.domain.GroupMatcherTest.students;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.apart;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.together;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.upt.studymatch.grouping.domain.GroupExplanation.AreaCoverage;
import pt.upt.studymatch.grouping.domain.GroupExplanation.Balance;
import pt.upt.studymatch.grouping.domain.GroupExplanation.MemberExplanation;

class GroupExplainerTest {

    /** Two areas keep every expected value easy to check by hand. */
    private final GroupScorer scorer = new GroupScorer(List.of("PROG", "DB"));
    private final GroupExplainer explainer =
            new GroupExplainer(scorer, Map.of("PROG", "Programming", "DB", "Databases"));

    private static MatchingCandidate student(long id, double prog, double db) {
        return new MatchingCandidate(id, Map.of("PROG", prog, "DB", db));
    }

    // group 1: coder + DB student -> PROG 90, DB 80, strength (60 + 55) / 2 = 57.5
    // group 2: two average students + a cold start -> PROG 50, DB 50, strength (50 + 40) / 2 = 45
    // mean strength 51.25 -> gaps +6.25 and -6.25
    private final List<MatchingCandidate> candidates = List.of(
            student(1, 90, 30), student(2, 30, 80),
            student(3, 50, 50), student(4, 40, 40), new MatchingCandidate(5, Map.of()));

    private final GroupAssignment assignment = new GroupAssignment(List.of(
            new MatchedGroup(1, List.of(1L, 2L), 85),
            new MatchedGroup(2, List.of(3L, 4L, 5L), 50)), 0, 7, Optional.empty());

    private GroupExplanation group(int number) {
        return explainer.explain(assignment, candidates).get(number - 1);
    }

    private static MemberExplanation member(GroupExplanation group, long studentId) {
        return group.members().stream().filter(member -> member.studentId() == studentId).findFirst().orElseThrow();
    }

    @Test
    void groupShowsItsScoreAndTheBestLevelPerArea() {
        GroupExplanation first = group(1);

        assertThat(first.number()).isEqualTo(1);
        assertThat(first.score()).isCloseTo(85, within(1e-9));
        assertThat(first.areas()).containsExactly(new AreaCoverage("PROG", 90.0), new AreaCoverage("DB", 80.0));
    }

    @Test
    void groupsAboveAndBelowTheMeanAreFlagged() {
        assertThat(group(1).strengthGap()).isCloseTo(6.25, within(1e-9));
        assertThat(group(1).balance()).isEqualTo(Balance.ABOVE_AVERAGE);
        assertThat(group(2).strengthGap()).isCloseTo(-6.25, within(1e-9));
        assertThat(group(2).balance()).isEqualTo(Balance.BELOW_AVERAGE);
    }

    @Test
    void groupTextSummarisesCoverageAndBalance() {
        assertThat(group(1).text()).isEqualTo("Covers 2 of 2 areas. Best area: Programming 90; weakest: Databases 80."
                + " Average level 57.5, 6.3 above the average of the groups.");
        assertThat(group(2).text()).isEqualTo("Covers 2 of 2 areas. Best level 50 in every covered area."
                + " Average level 45.0, 6.3 below the average of the groups.");
    }

    @Test
    void eachMemberIsTheBestInTheAreaTheyBring() {
        MemberExplanation coder = member(group(1), 1);
        MemberExplanation databases = member(group(1), 2);

        assertThat(coder.strongestAreas()).containsExactly("PROG");
        assertThat(coder.text()).isEqualTo("Strongest in the group in Programming (90).");
        assertThat(databases.strongestAreas()).containsExactly("DB");
        assertThat(databases.text()).isEqualTo("Strongest in the group in Databases (80).");
    }

    @Test
    void aMemberWhoIsNotTheBestAnywhereBalancesTheGroup() {
        MemberExplanation best = member(group(2), 3);
        MemberExplanation balancing = member(group(2), 4);

        assertThat(best.strongestAreas()).containsExactly("PROG", "DB");
        assertThat(best.text()).isEqualTo("Strongest in the group in Programming (50) and Databases (50).");
        assertThat(balancing.strongestAreas()).isEmpty();
        assertThat(balancing.text()).isEqualTo("Balances the group: overall level 40.0.");
    }

    @Test
    void aColdStartStudentIsNeverGivenALevel() {
        MemberExplanation coldStart = member(group(2), 5);

        assertThat(coldStart.strongestAreas()).isEmpty();
        assertThat(coldStart.text()).isEqualTo("No data yet (cold start): placed to balance the groups.");
    }

    @Test
    void tiedMembersAreBothTheBest() {
        GroupAssignment tie = new GroupAssignment(
                List.of(new MatchedGroup(1, List.of(1L, 2L), 70)), 0, 1, Optional.empty());

        GroupExplanation explanation =
                explainer.explain(tie, List.of(student(1, 70, 20), student(2, 70, 10))).get(0);

        assertThat(explanation.members()).allSatisfy(member -> assertThat(member.strongestAreas()).contains("PROG"));
        assertThat(member(explanation, 1).strongestAreas()).containsExactly("PROG", "DB");
    }

    @Test
    void anAreaNobodyHasDataForStaysEmpty() {
        GroupAssignment single = new GroupAssignment(
                List.of(new MatchedGroup(1, List.of(1L), 40)), 0, 1, Optional.empty());

        GroupExplanation explanation = explainer.explain(single,
                List.of(new MatchingCandidate(1, Map.of("PROG", 80.0)))).get(0);

        assertThat(explanation.areas()).containsExactly(new AreaCoverage("PROG", 80.0), new AreaCoverage("DB", null));
        assertThat(explanation.balance()).isEqualTo(Balance.BALANCED);
        assertThat(explanation.text()).isEqualTo("Covers 1 of 2 areas (no data in Databases)."
                + " Best level 80 in every covered area. Average level 80.0, close to the other groups.");
    }

    @ParameterizedTest(name = "gap {0} -> {1}")
    @CsvSource({
            "0, BALANCED",
            "5, BALANCED",
            "-5, BALANCED",
            "5.01, ABOVE_AVERAGE",
            "-5.01, BELOW_AVERAGE",
            "30, ABOVE_AVERAGE"
    })
    void balanceToleratesFivePoints(double gap, Balance expected) {
        assertThat(Balance.of(gap)).isEqualTo(expected);
    }

    @Test
    void explainsEveryGroupAndMemberOfARealMatch() {
        List<MatchingCandidate> classOf23 = students(23, 1);
        GroupAssignment matched = new GroupMatcher().match(classOf23, 42);

        List<GroupExplanation> explanations = new GroupExplainer().explain(matched, classOf23);

        assertThat(explanations).hasSize(matched.groups().size());
        for (int i = 0; i < explanations.size(); i++) {
            MatchedGroup group = matched.groups().get(i);
            GroupExplanation explanation = explanations.get(i);
            assertThat(explanation.number()).isEqualTo(group.number());
            assertThat(explanation.score()).isCloseTo(group.coverage(), within(1e-9));
            assertThat(explanation.areas()).hasSize(6);
            assertThat(explanation.members()).extracting(MemberExplanation::studentId)
                    .containsExactlyElementsOf(group.studentIds());
            assertThat(explanation.members()).allSatisfy(member -> assertThat(member.text()).isNotBlank());
        }
    }

    @Test
    void membersPlacedByAConstraintSayIt() {
        List<GroupExplanation> explained =
                explainer.explain(assignment, candidates, List.of(together(1L, 2L), apart(3L, 1L)));

        MemberExplanation coder = member(explained.get(0), 1);
        assertThat(coder.placedByConstraint()).isTrue();
        assertThat(coder.text())
                .isEqualTo("Strongest in the group in Programming (90). Placed by the teacher's constraint.");
        assertThat(member(explained.get(0), 2).placedByConstraint()).isTrue();
        assertThat(member(explained.get(1), 3).placedByConstraint()).isTrue();
        assertThat(member(explained.get(1), 4).placedByConstraint()).isFalse();
        assertThat(member(explained.get(1), 4).text()).isEqualTo("Balances the group: overall level 40.0.");
        assertThat(member(explained.get(1), 5).placedByConstraint()).isFalse();
    }

    @Test
    void withoutConstraintsNoMemberIsMarked() {
        List<GroupExplanation> explained = explainer.explain(assignment, candidates);

        assertThat(explained).isEqualTo(explainer.explain(assignment, candidates, List.of()));
        assertThat(explained.stream().flatMap(group -> group.members().stream()))
                .noneMatch(MemberExplanation::placedByConstraint);
    }

    @Test
    void marksEveryConstrainedStudentOfARealMatch() {
        List<MatchingCandidate> classOf23 = students(23, 1);
        List<MatchingConstraint> constraints = List.of(together(1L, 2L, 3L), apart(4L, 5L));
        GroupAssignment matched = new GroupMatcher().match(classOf23, constraints, 42);

        List<MemberExplanation> members = new GroupExplainer().explain(matched, classOf23, constraints).stream()
                .flatMap(group -> group.members().stream())
                .toList();

        assertThat(members).filteredOn(MemberExplanation::placedByConstraint)
                .extracting(MemberExplanation::studentId)
                .containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L);
    }

    @Test
    void rejectsAConstraintOnAStudentThatWasNotGiven() {
        assertThatThrownBy(() -> explainer.explain(assignment, candidates, List.of(together(1L, 99L))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Student 99");
    }

    @Test
    void rejectsAnAssignmentWithAStudentThatWasNotGiven() {
        assertThatThrownBy(() -> explainer.explain(assignment, candidates.subList(0, 4)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("student 5");
    }

    // PIT (#209): with a tie, the first area in the scorer's order is named; the boundary mutants survived.
    @ParameterizedTest(name = "PROG {0}, DB {1}, WEB {2}")
    @CsvSource(delimiter = '|', value = {
            "80 | 80 | 40 | Best area: Programming 80; weakest: Web 40.",
            "80 | 40 | 40 | Best area: Programming 80; weakest: Databases 40."
    })
    void aTieNamesTheFirstAreaInTheScorerOrder(double prog, double db, double web, String expected) {
        GroupExplainer threeAreas = new GroupExplainer(new GroupScorer(List.of("PROG", "DB", "WEB")),
                Map.of("PROG", "Programming", "DB", "Databases", "WEB", "Web"));
        GroupAssignment single = new GroupAssignment(
                List.of(new MatchedGroup(1, List.of(1L), 0)), 0, 7, Optional.empty());

        GroupExplanation group = threeAreas.explain(single,
                List.of(new MatchingCandidate(1, Map.of("PROG", prog, "DB", db, "WEB", web)))).get(0);

        assertThat(group.text()).contains(expected);
    }
}
