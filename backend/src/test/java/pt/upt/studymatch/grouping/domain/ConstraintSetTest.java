package pt.upt.studymatch.grouping.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.apart;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.together;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.upt.studymatch.grouping.domain.MatchingConstraint.Type;

class ConstraintSetTest {

    private static final List<Long> TWENTY = LongStream.rangeClosed(1, 20).boxed().toList();

    private static Set<Long> ids(int count) {
        return new HashSet<>(LongStream.rangeClosed(1, count).boxed().toList());
    }

    @ParameterizedTest(name = "{0} with {1} students -> valid: {2}")
    @CsvSource({
            "TOGETHER, 1, false",
            "TOGETHER, 2, true",
            "TOGETHER, 5, true",
            "TOGETHER, 6, false",
            "APART, 1, false",
            "APART, 2, true",
            "APART, 6, true"
    })
    void constraintSizesFollowAdr0004(Type type, int students, boolean valid) {
        if (valid) {
            assertThat(new MatchingConstraint(type, ids(students)).studentIds()).hasSize(students);
        } else {
            assertThatThrownBy(() -> new MatchingConstraint(type, ids(students)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void rejectsANullStudent() {
        Set<Long> withNull = new HashSet<>(Set.of(1L));
        withNull.add(null);

        assertThatThrownBy(() -> new MatchingConstraint(Type.APART, withNull))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsAnImmutableSetOfStudents() {
        MatchingConstraint constraint = new MatchingConstraint(Type.TOGETHER, Set.of(1L, 2L));

        assertThat(constraint.studentIds()).containsExactlyInAnyOrder(1L, 2L);
    }

    @Test
    void rejectsAStudentWhoIsNotAParticipant() {
        assertThatThrownBy(() -> ConstraintSet.of(List.of(together(1L, 99L)), TWENTY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Student 99");
    }

    @Test
    void togetherConstraintsSharingAStudentBecomeOneBlock() {
        ConstraintSet set = ConstraintSet.of(List.of(together(1L, 2L), together(2L, 3L), together(7L, 8L)), TWENTY);

        assertThat(set.blocks()).containsExactly(Set.of(1L, 2L, 3L), Set.of(7L, 8L));
        assertThat(set.isLocked(3)).isTrue();
        assertThat(set.isLocked(4)).isFalse();
    }

    @Test
    void mergedBlockLargerThanAGroupIsUnsatisfiable() {
        List<MatchingConstraint> chain = List.of(together(1L, 2L, 3L), together(3L, 4L, 5L), together(5L, 6L));

        assertThatThrownBy(() -> ConstraintSet.of(chain, TWENTY))
                .isInstanceOf(UnsatisfiableConstraintsException.class)
                .hasMessageContaining("[1, 2, 3, 4, 5, 6]")
                .hasMessageContaining("need a group of 6");
    }

    @Test
    void aPairBothTogetherAndApartIsUnsatisfiable() {
        assertThatThrownBy(() -> ConstraintSet.of(List.of(together(1L, 2L), apart(2L, 1L)), TWENTY))
                .isInstanceOf(UnsatisfiableConstraintsException.class)
                .hasMessage("Students 1 and 2 must be both together and apart");
    }

    @Test
    void togetherThroughAnotherStudentAndApartIsUnsatisfiable() {
        List<MatchingConstraint> constraints = List.of(together(1L, 2L), together(2L, 3L), apart(1L, 3L));

        assertThatThrownBy(() -> ConstraintSet.of(constraints, TWENTY))
                .isInstanceOf(UnsatisfiableConstraintsException.class)
                .hasMessage("Students 1 and 3 must be both together and apart");
    }

    @ParameterizedTest(name = "{0} apart students, {1} groups -> fits: {2}")
    @CsvSource({"2, 2, true", "3, 3, true", "3, 2, false", "5, 4, false"})
    void apartNeedsOneGroupPerStudent(int apartStudents, int groups, boolean fits) {
        ConstraintSet set = ConstraintSet.of(
                List.of(new MatchingConstraint(Type.APART, ids(apartStudents))), TWENTY);
        List<Integer> sizes = Collections.nCopies(groups, 5);

        if (fits) {
            set.checkSizes(sizes);
        } else {
            assertThatThrownBy(() -> set.checkSizes(sizes))
                    .isInstanceOf(UnsatisfiableConstraintsException.class)
                    .hasMessageContaining("needs " + apartStudents + " groups; there are only " + groups);
        }
    }

    @Test
    void aBlockMustFitTheLargestPlannedGroup() {
        // 6 students -> closest split 3 + 3 (D2): a together block of 4 cannot fit
        ConstraintSet four = ConstraintSet.of(List.of(together(1L, 2L, 3L, 4L)), TWENTY);
        ConstraintSet three = ConstraintSet.of(List.of(together(1L, 2L, 3L)), TWENTY);

        assertThatThrownBy(() -> four.checkSizes(List.of(3, 3)))
                .isInstanceOf(UnsatisfiableConstraintsException.class)
                .hasMessageContaining("largest group has 3 places");
        three.checkSizes(List.of(3, 3));
    }

    @Test
    void apartPartnersAreSymmetricAndBlockJoining() {
        ConstraintSet set = ConstraintSet.of(List.of(apart(1L, 2L, 3L)), TWENTY);

        assertThat(set.apartFrom(2)).containsExactlyInAnyOrder(1L, 3L);
        assertThat(set.apartFrom(9)).isEmpty();
        assertThat(set.canJoin(1, List.of(4L, 5L))).isTrue();
        assertThat(set.canJoin(1, List.of(4L, 3L))).isFalse();
        assertThat(set.isConstrained(3)).isTrue();
        assertThat(set.isLocked(3)).isFalse();
    }

    @Test
    void checksWhetherGroupsRespectEveryConstraint() {
        ConstraintSet set = ConstraintSet.of(List.of(together(1L, 2L), apart(3L, 4L)), TWENTY);

        assertThat(set.isSatisfiedBy(List.of(List.of(1L, 2L, 3L), List.of(4L, 5L)))).isTrue();
        assertThat(set.isSatisfiedBy(List.of(List.of(1L, 3L), List.of(2L, 4L)))).isFalse();
        assertThat(set.isSatisfiedBy(List.of(List.of(1L, 2L, 3L, 4L), List.of(5L)))).isFalse();
    }

    @Test
    void noConstraintsIsEmpty() {
        assertThat(ConstraintSet.NONE.isEmpty()).isTrue();
        assertThat(ConstraintSet.of(List.of(), TWENTY).isEmpty()).isTrue();
        assertThat(ConstraintSet.NONE.isSatisfiedBy(List.of(List.of(1L, 2L)))).isTrue();
    }

    // PIT (#209): blocks() promises the order of the smallest student id, whatever order the constraints come in.
    @Test
    void blocksAreOrderedByTheirSmallestStudentId() {
        ConstraintSet set = ConstraintSet.of(List.of(together(17L, 18L), together(5L, 6L)), TWENTY);

        assertThat(set.blocks()).containsExactly(Set.of(5L, 6L), Set.of(17L, 18L));
    }

    @Test
    void apartPartnersCannotBeChangedFromOutside() {
        ConstraintSet set = ConstraintSet.of(List.of(apart(1L, 2L)), TWENTY);

        assertThatThrownBy(() -> set.apartFrom(1).add(3L)).isInstanceOf(UnsupportedOperationException.class);
    }
}
