package pt.upt.studymatch.academic.domain;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.common.domain.Grade;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class EnrolmentTest {

    @Test
    void returnsEmptyWhenThereAreNoAttempts() {
        Enrolment enrolment = new Enrolment(
            null, null, "2026/27", EnrolmentStatus.ENROLLED
        );

        assertEquals(EnrolmentStatus.ENROLLED, enrolment.getStatus());
        assertTrue(enrolment.bestPassingGrade().isEmpty());
    }

    @Test
    void returnsEmptyWhenNoAttemptHasPassingGradeAndMarksFailed() {
        Enrolment enrolment = new Enrolment(
            null, null, "2026/27", EnrolmentStatus.ENROLLED
        );

        enrolment.addAttempt(new Attempt(
            enrolment, AssessmentSeason.NORMAL,
            new Grade(8), LocalDate.of(2027, 1, 15)
        ));
        enrolment.addAttempt(new Attempt(
            enrolment, AssessmentSeason.RECURSO,
            new Grade(9), LocalDate.of(2027, 2, 15)
        ));

        assertEquals(EnrolmentStatus.FAILED, enrolment.getStatus());
        assertTrue(enrolment.bestPassingGrade().isEmpty());
    }

    @Test
    void considersGradeTenAsPassingAndMarksPassed() {
        Enrolment enrolment = new Enrolment(
            null, null, "2026/27", EnrolmentStatus.ENROLLED
        );

        enrolment.addAttempt(new Attempt(
            enrolment, AssessmentSeason.NORMAL,
            new Grade(10), LocalDate.of(2027, 1, 15)
        ));

        assertEquals(EnrolmentStatus.PASSED, enrolment.getStatus());
        assertEquals(
            new Grade(10),
            enrolment.bestPassingGrade().orElseThrow()
        );
    }

    @Test
    void returnsHighestPassingGradeAcrossAllAttempts() {
        Enrolment enrolment = new Enrolment(
            null, null, "2026/27", EnrolmentStatus.ENROLLED
        );

        enrolment.addAttempt(new Attempt(
            enrolment, AssessmentSeason.NORMAL,
            new Grade(12), LocalDate.of(2027, 1, 15)
        ));
        enrolment.addAttempt(new Attempt(
            enrolment, AssessmentSeason.RECURSO,
            new Grade(9), LocalDate.of(2027, 2, 15)
        ));
        enrolment.addAttempt(new Attempt(
            enrolment, AssessmentSeason.MELHORIA,
            new Grade(18), LocalDate.of(2027, 3, 15)
        ));

        assertEquals(EnrolmentStatus.PASSED, enrolment.getStatus());
        assertEquals(
            new Grade(18),
            enrolment.bestPassingGrade().orElseThrow()
        );
    }

    @Test
    void rejectsImprovementAttemptWhenEnrolmentIsNotPassed() {
        Enrolment enrolment = new Enrolment(
            null, null, "2026/27", EnrolmentStatus.ENROLLED
        );
        enrolment.addAttempt(new Attempt(
            enrolment, AssessmentSeason.NORMAL,
            new Grade(8), LocalDate.of(2027, 1, 15)
        ));

        Attempt melhoria = new Attempt(
            enrolment, AssessmentSeason.MELHORIA,
            new Grade(15), LocalDate.of(2027, 3, 15)
        );

        assertThrows(IllegalArgumentException.class, () -> enrolment.addAttempt(melhoria));
    }

    @Test
    void recalculatesStatusWhenAttemptIsUpdatedOrRemoved() {
        Enrolment enrolment = new Enrolment(
            null, null, "2026/27", EnrolmentStatus.ENROLLED
        );
        Attempt attempt = new Attempt(
            enrolment, AssessmentSeason.NORMAL,
            new Grade(14), LocalDate.of(2027, 1, 15)
        );
        ReflectionTestUtils.setField(attempt, "id", 10L);
        enrolment.addAttempt(attempt);
        assertEquals(EnrolmentStatus.PASSED, enrolment.getStatus());

        enrolment.updateAttempt(10L, AssessmentSeason.NORMAL, new Grade(7), LocalDate.of(2027, 1, 15));
        assertEquals(EnrolmentStatus.FAILED, enrolment.getStatus());

        enrolment.removeAttempt(10L);
        assertEquals(EnrolmentStatus.ENROLLED, enrolment.getStatus());
    }

    @Test
    void withdrawMarksEnrolmentWithdrawnClearsEvidenceAndBlocksMutations() {
        Enrolment enrolment = new Enrolment(
            null, null, "2026/27", EnrolmentStatus.ENROLLED
        );
        enrolment.addAttempt(new Attempt(
            enrolment, AssessmentSeason.NORMAL,
            new Grade(15), LocalDate.of(2027, 1, 15)
        ));

        Instant now = Instant.parse("2026-12-09T18:00:00Z");
        enrolment.withdraw(now);

        assertEquals(EnrolmentStatus.WITHDRAWN, enrolment.getStatus());
        assertEquals(now, enrolment.getWithdrawnAt());
        assertTrue(enrolment.bestPassingGrade().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> enrolment.withdraw(now));
        assertThrows(IllegalArgumentException.class, () -> enrolment.addAttempt(
            new Attempt(enrolment, AssessmentSeason.MELHORIA, new Grade(17), LocalDate.of(2027, 3, 15))
        ));
    }
}
