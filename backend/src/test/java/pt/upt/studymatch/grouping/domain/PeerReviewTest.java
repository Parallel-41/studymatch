package pt.upt.studymatch.grouping.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PeerReviewTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    /** Group 1 = students 1–5, group 2 = students 6–9. */
    private static final GroupFormation FORMATION = new GroupFormation(new GroupGeneration(1L, NOW, 7, 50, null,
        List.of(group(1, 1, 5), group(2, 6, 9))), NOW);

    private static StudentGroup group(int number, long first, long last) {
        List<GroupMember> members = LongStream.rangeClosed(first, last)
            .mapToObj(id -> new GroupMember(id, "N" + id, "Student " + id, "", List.of()))
            .toList();
        return new StudentGroup(number, 50, "", List.of(), members);
    }

    @Test
    void aStudentReviewsAGroupMate() {
        PeerReview review = new PeerReview(FORMATION, 1, 2, 4, "  Always on time.  ", NOW);

        assertEquals(1L, review.getReviewerId());
        assertEquals(2L, review.getRevieweeId());
        assertEquals(4, review.getScore());
        assertEquals("Always on time.", review.getComment());
        assertEquals(NOW, review.getCreatedAt());
    }

    @Test
    void aBlankCommentIsNoComment() {
        assertNull(new PeerReview(FORMATION, 6, 9, 1, "   ", NOW).getComment());
        assertNull(new PeerReview(FORMATION, 6, 9, 5, null, NOW).getComment());
    }

    @Test
    void onlyGroupMatesOtherThanOneself() {
        assertThrows(InvalidPeerReviewException.class, () -> new PeerReview(FORMATION, 1, 1, 3, null, NOW));
        assertThrows(InvalidPeerReviewException.class, () -> new PeerReview(FORMATION, 1, 6, 3, null, NOW));
        assertThrows(InvalidPeerReviewException.class, () -> new PeerReview(FORMATION, 1, 42, 3, null, NOW));
        assertThrows(InvalidPeerReviewException.class, () -> new PeerReview(FORMATION, 42, 1, 3, null, NOW));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 6, 10})
    void theScoreIsFromOneToFive(int score) {
        assertThrows(InvalidPeerReviewException.class, () -> new PeerReview(FORMATION, 1, 2, score, null, NOW));
    }

    @Test
    void theCommentHasUpTo500Characters() {
        assertEquals(500, new PeerReview(FORMATION, 1, 2, 3, "x".repeat(500), NOW).getComment().length());
        assertThrows(InvalidPeerReviewException.class,
            () -> new PeerReview(FORMATION, 1, 2, 3, "x".repeat(501), NOW));
    }
}
