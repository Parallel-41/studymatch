package pt.upt.studymatch.grouping.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Moves in a formation (#192): group sizes 4–5, the teacher's constraints, and no change once accepted. */
class GroupFormationTest {

    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    /** Group 1 = students 1–5, group 2 = students 6–9. */
    private static GroupFormation formation() {
        return new GroupFormation(new GroupGeneration(1L, NOW, 7, 50, null,
            List.of(group(1, 1, 5), group(2, 6, 9))), NOW);
    }

    private static StudentGroup group(int number, long first, long last) {
        List<GroupMember> members = LongStream.rangeClosed(first, last)
            .mapToObj(id -> new GroupMember(id, "N" + id, "Student " + id, "", List.of()))
            .toList();
        return new StudentGroup(number, 50, "", List.of(), members);
    }

    private static ConstraintSet rules(MatchingConstraint... constraints) {
        return ConstraintSet.of(List.of(constraints), LongStream.rangeClosed(1, 9).boxed().toList());
    }

    @Test
    void copiesTheGroupsOfTheGeneration() {
        assertEquals(List.of(List.of(1L, 2L, 3L, 4L, 5L), List.of(6L, 7L, 8L, 9L)), formation().groups());
    }

    @Test
    void movesAStudentWhenBothGroupsKeepFourToFive() {
        GroupFormation formation = formation();
        formation.move(1, 2, rules(), 4, 5);
        assertEquals(List.of(List.of(2L, 3L, 4L, 5L), List.of(1L, 6L, 7L, 8L, 9L)), formation.groups());
    }

    @Test
    void refusesAMoveThatLeavesAGroupWithThreeOrSix() {
        GroupFormation formation = formation();
        assertThrows(InvalidMoveException.class, () -> formation.move(6, 1, rules(), 4, 5));
        formation.move(1, 2, rules(), 4, 5);
        assertThrows(InvalidMoveException.class, () -> formation.move(2, 2, rules(), 4, 5));
    }

    @Test
    void usesTheSizesOfTheContext() {
        GroupFormation formation = formation();
        // with 3 to 6 per group (#189) the group of 4 may give a student to the group of 5
        formation.move(6, 1, rules(), 3, 6);
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L, 6L), formation.groups().get(0));
    }

    @Test
    void groupsAlreadyOutsideTheRangeMayMoveWithoutGettingWorse() {
        // 7 students cannot fit in 4-5: the planner gives 4+3 with a warning
        GroupFormation seven = new GroupFormation(new GroupGeneration(1L, NOW, 7, 50, "warning",
            List.of(group(1, 1, 4), group(2, 5, 7))), NOW);
        seven.move(1, 2, rules(), 4, 5);
        assertEquals(List.of(List.of(2L, 3L, 4L), List.of(1L, 5L, 6L, 7L)), seven.groups());

        // 6 students (3+3): a group of 2 would be worse than any group now
        GroupFormation six = new GroupFormation(new GroupGeneration(1L, NOW, 7, 50, "warning",
            List.of(group(1, 1, 3), group(2, 4, 6))), NOW);
        assertThrows(InvalidMoveException.class, () -> six.move(1, 2, rules(), 4, 5));
    }

    @Test
    void refusesAMoveThatBreaksAConstraint() {
        GroupFormation formation = formation();
        MatchingConstraint together = new MatchingConstraint(MatchingConstraint.Type.TOGETHER, Set.of(1L, 2L));
        MatchingConstraint apart = new MatchingConstraint(MatchingConstraint.Type.APART, Set.of(3L, 6L));
        assertThrows(InvalidMoveException.class, () -> formation.move(1, 2, rules(together), 4, 5));
        assertThrows(InvalidMoveException.class, () -> formation.move(3, 2, rules(apart), 4, 5));
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L), formation.groups().get(0));
    }

    @Test
    void aConstraintAddedAfterTheGenerationOnlyLimitsItsOwnStudents() {
        GroupFormation formation = formation();
        // 1 and 2 must be apart but the generation put them together
        ConstraintSet rules = rules(new MatchingConstraint(MatchingConstraint.Type.APART, Set.of(1L, 2L)));
        formation.move(5, 2, rules, 4, 5);
        assertEquals(List.of(List.of(1L, 2L, 3L, 4L), List.of(5L, 6L, 7L, 8L, 9L)), formation.groups());
    }

    @Test
    void refusesUnknownStudentsAndGroups() {
        GroupFormation formation = formation();
        assertThrows(InvalidMoveException.class, () -> formation.move(99, 2, rules(), 4, 5));
        assertThrows(InvalidMoveException.class, () -> formation.move(1, 3, rules(), 4, 5));
        assertThrows(InvalidMoveException.class, () -> formation.move(1, 1, rules(), 4, 5));
    }

    @Test
    void anAcceptedFormationCannotChange() {
        GroupFormation formation = formation();
        formation.accept(NOW);
        assertTrue(formation.isAccepted());
        assertThrows(InvalidContextStateException.class, () -> formation.move(1, 2, rules(), 4, 5));
        assertThrows(InvalidContextStateException.class, () -> formation.accept(NOW));
    }
}
