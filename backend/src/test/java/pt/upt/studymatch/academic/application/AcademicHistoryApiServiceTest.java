package pt.upt.studymatch.academic.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.academic.api.AttemptRequest;
import pt.upt.studymatch.academic.api.CourseUnitResponse;
import pt.upt.studymatch.academic.api.HistoryResponse;
import pt.upt.studymatch.academic.domain.AssessmentSeason;
import pt.upt.studymatch.academic.domain.Attempt;
import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.academic.domain.Enrolment;
import pt.upt.studymatch.academic.domain.EnrolmentStatus;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AcademicHistoryApiServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private CourseUnitRepository courseUnitRepository;

    @Mock
    private EnrolmentRepository enrolmentRepository;

    private Clock fixedClock;
    private AcademicHistoryApiService service;
    private DegreeProgram degreeProgram;
    private Student student;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneOffset.UTC);
        service = new AcademicHistoryApiService(studentRepository, courseUnitRepository, enrolmentRepository, fixedClock);
        degreeProgram = new DegreeProgram("LEI", "Licenciatura em Engenharia Informática");
        student = new Student("2024001", "Ana Silva", "ana@example.com", 2024, degreeProgram);
        ReflectionTestUtils.setField(student, "id", 1L);
    }

    @Test
    void historyThrowsWhenStudentDoesNotExist() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(StudentNotFoundException.class, () -> service.history(99L));
        verifyNoInteractions(enrolmentRepository);
    }

    @Test
    void historyReturnsEmptyYearsWhenStudentHasNoEnrolments() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(enrolmentRepository.findAllByStudentId(1L)).thenReturn(List.of());

        HistoryResponse response = service.history(1L);

        assertTrue(response.years().isEmpty());
    }

    @Test
    void historyGroupsByYearDescSemesterAscAndUnitCodeAscWithBestPassingGrade() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));

        CourseUnit prog2 = courseUnit(10L, "PROG2", "Programação II", 1, 2, 6);
        CourseUnit db1 = courseUnit(11L, "DB1", "Bases de Dados I", 2, 1, 6);
        CourseUnit web1 = courseUnit(12L, "WEB1", "Desenvolvimento Web", 2, 1, 6);

        Enrolment olderEnrolment = new Enrolment(student, prog2, "2023/24", EnrolmentStatus.PASSED);
        olderEnrolment.addAttempt(new Attempt(olderEnrolment, AssessmentSeason.RECURSO, new Grade(15), LocalDate.of(2024, 7, 10)));
        olderEnrolment.addAttempt(new Attempt(olderEnrolment, AssessmentSeason.NORMAL, new Grade(8), LocalDate.of(2024, 6, 15)));

        Enrolment sem1Web = new Enrolment(student, web1, "2024/25", EnrolmentStatus.FAILED);
        Attempt nullGradeAttempt = new Attempt(sem1Web, AssessmentSeason.NORMAL, new Grade(7), LocalDate.of(2025, 1, 20));
        ReflectionTestUtils.setField(nullGradeAttempt, "grade", null);
        sem1Web.addAttempt(nullGradeAttempt);

        Enrolment sem1Db = new Enrolment(student, db1, "2024/25", EnrolmentStatus.PASSED);
        sem1Db.addAttempt(new Attempt(sem1Db, AssessmentSeason.NORMAL, new Grade(12), LocalDate.of(2025, 1, 18)));
        sem1Db.addAttempt(new Attempt(sem1Db, AssessmentSeason.MELHORIA, new Grade(16), LocalDate.of(2025, 1, 18)));

        Enrolment sem2Prog2 = new Enrolment(student, prog2, "2024/25", EnrolmentStatus.PASSED);
        sem2Prog2.addAttempt(new Attempt(sem2Prog2, AssessmentSeason.NORMAL, new Grade(14), LocalDate.of(2025, 6, 20)));

        when(enrolmentRepository.findAllByStudentId(1L))
            .thenReturn(List.of(olderEnrolment, sem1Web, sem1Db, sem2Prog2));

        HistoryResponse response = service.history(1L);

        assertEquals(2, response.years().size());
        assertEquals("2024/25", response.years().get(0).academicYear());
        assertEquals("2023/24", response.years().get(1).academicYear());

        List<HistoryResponse.Semester> semesters2024 = response.years().get(0).semesters();
        assertEquals(2, semesters2024.size());
        assertEquals(1, semesters2024.get(0).semester());
        assertEquals(2, semesters2024.get(1).semester());

        List<HistoryResponse.Unit> sem1Units = semesters2024.get(0).units();
        assertEquals(List.of("DB1", "WEB1"), sem1Units.stream().map(HistoryResponse.Unit::code).toList());

        HistoryResponse.Unit dbUnit = sem1Units.get(0);
        assertEquals(16, dbUnit.bestGrade());
        assertEquals(2, dbUnit.attempts().size());
        assertEquals("MELHORIA", dbUnit.attempts().get(0).season());
        assertEquals(16, dbUnit.attempts().get(0).grade());
        assertEquals("NORMAL", dbUnit.attempts().get(1).season());
        assertEquals(12, dbUnit.attempts().get(1).grade());

        HistoryResponse.Unit webUnit = sem1Units.get(1);
        assertNull(webUnit.bestGrade());
        assertNull(webUnit.attempts().get(0).grade());
    }

    @Test
    void addAttemptThrowsWhenStudentDoesNotExist() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());
        AttemptRequest request = new AttemptRequest("PROG1", "2024/25", AssessmentSeason.NORMAL, 14);

        assertThrows(StudentNotFoundException.class, () -> service.addAttempt(99L, request));
        verifyNoInteractions(courseUnitRepository, enrolmentRepository);
    }

    @Test
    void addAttemptThrowsWhenCourseUnitCodeIsUnknown() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(courseUnitRepository.findByCode("UNKNOWN")).thenReturn(Optional.empty());
        AttemptRequest request = new AttemptRequest("UNKNOWN", "2024/25", AssessmentSeason.NORMAL, 14);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.addAttempt(1L, request));
        assertTrue(ex.getMessage().contains("Unknown course unit: UNKNOWN"));
        verifyNoInteractions(enrolmentRepository);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"2024", "24/25", "2024-25", "abcd/ef"})
    void addAttemptRejectsMalformedAcademicYearFormat(String invalidYear) {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        CourseUnit unit = courseUnit(10L, "PROG1", "Programação I", 1, 1, 6);
        when(courseUnitRepository.findByCode("PROG1")).thenReturn(Optional.of(unit));
        AttemptRequest request = new AttemptRequest("PROG1", invalidYear, AssessmentSeason.NORMAL, 14);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.addAttempt(1L, request));
        assertEquals("Academic year must have format YYYY/YY.", ex.getMessage());
        verifyNoInteractions(enrolmentRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2024/24", "2024/26", "1999/01"})
    void addAttemptRejectsNonConsecutiveAcademicYears(String nonConsecutiveYear) {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        CourseUnit unit = courseUnit(10L, "PROG1", "Programação I", 1, 1, 6);
        when(courseUnitRepository.findByCode("PROG1")).thenReturn(Optional.of(unit));
        AttemptRequest request = new AttemptRequest("PROG1", nonConsecutiveYear, AssessmentSeason.NORMAL, 14);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.addAttempt(1L, request));
        assertEquals("Academic year must span consecutive years.", ex.getMessage());
        verifyNoInteractions(enrolmentRepository);
    }

    @Test
    void addAttemptCreatesNewEnrolmentWhenNoneExists() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        CourseUnit unit = courseUnit(10L, "PROG1", "Programação I", 1, 1, 6);
        when(courseUnitRepository.findByCode("PROG1")).thenReturn(Optional.of(unit));
        when(enrolmentRepository.findByStudentIdAndCourseUnitIdAndAcademicYear(1L, 10L, "2024/25"))
            .thenReturn(Optional.empty());

        AttemptRequest request = new AttemptRequest("PROG1", "2024/25", AssessmentSeason.NORMAL, 15);
        service.addAttempt(1L, request);

        ArgumentCaptor<Enrolment> captor = ArgumentCaptor.forClass(Enrolment.class);
        verify(enrolmentRepository).save(captor.capture());
        Enrolment saved = captor.getValue();
        assertEquals("2024/25", saved.getAcademicYear());
        assertEquals(1, saved.getAttempts().size());
        assertEquals(AssessmentSeason.NORMAL, saved.getAttempts().get(0).getSeason());
        assertEquals(15, saved.getAttempts().get(0).getGrade().value());
        assertEquals(LocalDate.of(2026, 12, 3), saved.getAttempts().get(0).getDate());
    }

    @Test
    void addAttemptAppendsToExistingEnrolmentForDifferentSeason() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        CourseUnit unit = courseUnit(10L, "PROG1", "Programação I", 1, 1, 6);
        when(courseUnitRepository.findByCode("PROG1")).thenReturn(Optional.of(unit));

        Enrolment existing = new Enrolment(student, unit, "2024/25", EnrolmentStatus.ENROLLED);
        existing.addAttempt(new Attempt(existing, AssessmentSeason.NORMAL, new Grade(11), LocalDate.of(2025, 1, 20)));
        when(enrolmentRepository.findByStudentIdAndCourseUnitIdAndAcademicYear(1L, 10L, "2024/25"))
            .thenReturn(Optional.of(existing));

        service.addAttempt(1L, new AttemptRequest("PROG1", "2024/25", AssessmentSeason.MELHORIA, 17));

        verify(enrolmentRepository).save(existing);
        assertEquals(2, existing.getAttempts().size());
    }

    @Test
    void addAttemptRejectsDuplicateSeasonOnSameEnrolment() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        CourseUnit unit = courseUnit(10L, "PROG1", "Programação I", 1, 1, 6);
        when(courseUnitRepository.findByCode("PROG1")).thenReturn(Optional.of(unit));

        Enrolment existing = new Enrolment(student, unit, "2024/25", EnrolmentStatus.ENROLLED);
        existing.addAttempt(new Attempt(existing, AssessmentSeason.NORMAL, new Grade(11), LocalDate.of(2025, 1, 20)));
        when(enrolmentRepository.findByStudentIdAndCourseUnitIdAndAcademicYear(1L, 10L, "2024/25"))
            .thenReturn(Optional.of(existing));

        AttemptRequest duplicate = new AttemptRequest("PROG1", "2024/25", AssessmentSeason.NORMAL, 14);
        assertThrows(DataIntegrityViolationException.class, () -> service.addAttempt(1L, duplicate));
        verify(enrolmentRepository, never()).save(any());
    }

    @Test
    void courseUnitsReturnsAllUnitsSortedByCode() {
        CourseUnit web1 = courseUnit(3L, "WEB1", "Desenvolvimento Web", 2, 1, 6);
        CourseUnit alg1 = courseUnit(1L, "ALG1", "Algoritmos", 1, 1, 6);
        CourseUnit db1 = courseUnit(2L, "DB1", "Bases de Dados I", 2, 1, 6);
        when(courseUnitRepository.findAll()).thenReturn(List.of(web1, alg1, db1));

        List<CourseUnitResponse> result = service.courseUnits();

        assertEquals(
            List.of(CourseUnitResponse.from(alg1), CourseUnitResponse.from(db1), CourseUnitResponse.from(web1)),
            result
        );
    }

    private CourseUnit courseUnit(Long id, String code, String name, int curricularYear, int semester, int ects) {
        CourseUnit unit = new CourseUnit(code, name, curricularYear, semester, ects, degreeProgram);
        ReflectionTestUtils.setField(unit, "id", id);
        return unit;
    }
}
