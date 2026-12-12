package pt.upt.studymatch.academic.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.academic.api.CreateEnrolmentRequest;
import pt.upt.studymatch.academic.api.EnrolmentAttemptRequest;
import pt.upt.studymatch.academic.api.TrajectoryResponse;
import pt.upt.studymatch.academic.domain.AssessmentSeason;
import pt.upt.studymatch.academic.domain.Attempt;
import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.academic.domain.Enrolment;
import pt.upt.studymatch.academic.domain.EnrolmentStatus;
import pt.upt.studymatch.academic.domain.EvidenceGrade;
import pt.upt.studymatch.academic.infrastructure.CourseUnitRepository;
import pt.upt.studymatch.academic.infrastructure.EnrolmentRepository;
import pt.upt.studymatch.common.domain.Grade;
import pt.upt.studymatch.student.application.StudentNotFoundException;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TrajectoryApiServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-09T12:00:00Z");

    private StudentRepository studentRepository;
    private CourseUnitRepository courseUnitRepository;
    private EnrolmentRepository enrolmentRepository;
    private AcademicHistoryService academicHistoryService;
    private TrajectoryApiService service;

    private Student student;
    private CourseUnit unit;

    @BeforeEach
    void setUp() {
        studentRepository = mock(StudentRepository.class);
        courseUnitRepository = mock(CourseUnitRepository.class);
        enrolmentRepository = mock(EnrolmentRepository.class);
        academicHistoryService = mock(AcademicHistoryService.class);
        service = new TrajectoryApiService(
            studentRepository,
            courseUnitRepository,
            enrolmentRepository,
            academicHistoryService,
            Clock.fixed(NOW, ZoneOffset.UTC)
        );

        DegreeProgram lei = new DegreeProgram("LEI", "Software Engineering");
        student = new Student("2024001", "Ana Silva", "ana@upt.pt", 2024, lei);
        ReflectionTestUtils.setField(student, "id", 1L);

        unit = new CourseUnit("PROG1", "Programming I", 1, 1, 6, lei);
        ReflectionTestUtils.setField(unit, "id", 2L);

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(courseUnitRepository.findByCode("PROG1")).thenReturn(Optional.of(unit));
        when(enrolmentRepository.save(any(Enrolment.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void trajectoryAggregatesCompletedEctsWeightedAverageAndInProgressUnits() {
        Enrolment passed = new Enrolment(student, unit, "2024/25", EnrolmentStatus.ENROLLED);
        ReflectionTestUtils.setField(passed, "id", 10L);
        Attempt attempt = new Attempt(passed, AssessmentSeason.NORMAL, new Grade(16), LocalDate.of(2025, 1, 20));
        ReflectionTestUtils.setField(attempt, "id", 100L);
        passed.addAttempt(attempt);

        Enrolment active = new Enrolment(student, unit, "2025/26", EnrolmentStatus.ENROLLED);
        ReflectionTestUtils.setField(active, "id", 11L);

        when(enrolmentRepository.findAllByStudentId(1L)).thenReturn(List.of(passed, active));
        when(academicHistoryService.evidenceGradesFor(1L))
            .thenReturn(List.of(new EvidenceGrade("PROG1", 6, new Grade(16), 1)));

        TrajectoryResponse response = service.trajectory(1L);

        assertEquals(6, response.summary().completedEcts());
        assertEquals(16.0, response.summary().weightedAverage());
        assertEquals(1, response.summary().passedUnits());
        assertEquals(1, response.summary().inProgressUnits());
        assertEquals(2, response.years().size());
        assertEquals("2025/26", response.years().get(0).academicYear());
    }

    @Test
    void trajectoryWithNoPassedUnitsReturnsNullWeightedAverage() {
        when(enrolmentRepository.findAllByStudentId(1L)).thenReturn(List.of());
        when(academicHistoryService.evidenceGradesFor(1L)).thenReturn(List.of());

        TrajectoryResponse response = service.trajectory(1L);
        assertEquals(0, response.summary().completedEcts());
        assertNull(response.summary().weightedAverage());
    }

    @Test
    void createEnrolmentValidatesYearAndReturnsExistingIfDuplicate() {
        assertThrows(IllegalArgumentException.class,
            () -> service.createEnrolment(1L, new CreateEnrolmentRequest("PROG1", "2024/26")));
        assertThrows(IllegalArgumentException.class,
            () -> service.createEnrolment(1L, new CreateEnrolmentRequest("UNKNOWN", "2024/25")));

        when(enrolmentRepository.findByStudentIdAndCourseUnitIdAndAcademicYear(1L, 2L, "2024/25"))
            .thenReturn(Optional.empty());
        var created = service.createEnrolment(1L, new CreateEnrolmentRequest("PROG1", "2024/25"));
        assertTrue(created.created());
        assertEquals("ENROLLED", created.enrolment().status());

        Enrolment existing = new Enrolment(student, unit, "2024/25", EnrolmentStatus.ENROLLED);
        ReflectionTestUtils.setField(existing, "id", 10L);
        when(enrolmentRepository.findByStudentIdAndCourseUnitIdAndAcademicYear(1L, 2L, "2024/25"))
            .thenReturn(Optional.of(existing));
        var reused = service.createEnrolment(1L, new CreateEnrolmentRequest("PROG1", "2024/25"));
        assertFalse(reused.created());
        assertEquals(10L, reused.enrolment().id());
    }

    @Test
    void attemptCrudWithdrawAndDeleteLifecycle() {
        Enrolment enrolment = new Enrolment(student, unit, "2024/25", EnrolmentStatus.ENROLLED);
        ReflectionTestUtils.setField(enrolment, "id", 10L);
        when(enrolmentRepository.findById(10L)).thenReturn(Optional.of(enrolment));

        assertThrows(IllegalArgumentException.class, () -> service.addAttempt(
            10L, new EnrolmentAttemptRequest(AssessmentSeason.NORMAL, 12, LocalDate.of(2099, 1, 1))));

        TrajectoryResponse.AttemptView added = service.addAttempt(
            10L, new EnrolmentAttemptRequest(AssessmentSeason.NORMAL, 14, null));
        assertEquals(LocalDate.of(2026, 12, 9), added.date());
        assertEquals(EnrolmentStatus.PASSED, enrolment.getStatus());

        assertThrows(DataIntegrityViolationException.class, () -> service.addAttempt(
            10L, new EnrolmentAttemptRequest(AssessmentSeason.NORMAL, 15, LocalDate.of(2026, 12, 9))));

        Attempt persisted = enrolment.getAttempts().get(0);
        ReflectionTestUtils.setField(persisted, "id", 55L);

        TrajectoryResponse.AttemptView updated = service.updateAttempt(
            10L, 55L, new EnrolmentAttemptRequest(AssessmentSeason.NORMAL, 17, LocalDate.of(2026, 12, 8)));
        assertEquals(17, updated.grade());

        service.deleteAttempt(10L, 55L);
        assertEquals(EnrolmentStatus.ENROLLED, enrolment.getStatus());

        TrajectoryResponse.EnrolmentView withdrawn = service.withdrawEnrolment(10L);
        assertEquals("WITHDRAWN", withdrawn.status());
        assertNotNull(withdrawn.withdrawnAt());

        service.deleteEnrolment(10L);
        verify(enrolmentRepository).delete(enrolment);
    }

    @Test
    void missingResourcesThrowNotFoundExceptions() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());
        when(enrolmentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(StudentNotFoundException.class, () -> service.trajectory(99L));
        assertThrows(EnrolmentNotFoundException.class, () -> service.deleteEnrolment(99L));
    }
}
