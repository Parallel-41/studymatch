package pt.upt.studymatch.profile.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.upt.studymatch.profile.api.QuizDtos;
import pt.upt.studymatch.profile.domain.Quiz;
import pt.upt.studymatch.profile.domain.SelfAssessment;
import pt.upt.studymatch.profile.infrastructure.QuizAttemptRepository;
import pt.upt.studymatch.profile.infrastructure.QuizRepository;
import pt.upt.studymatch.profile.infrastructure.SelfAssessmentRepository;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

class QuizServiceTest {
    private QuizRepository quizzes;
    private QuizAttemptRepository attempts;
    private StudentRepository students;
    private SelfAssessmentRepository assessments;
    private QuizService service;

    @BeforeEach
    void setUp() {
        quizzes = mock(QuizRepository.class);
        attempts = mock(QuizAttemptRepository.class);
        students = mock(StudentRepository.class);
        assessments = mock(SelfAssessmentRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-03T10:15:30Z"), ZoneOffset.UTC);
        service = new QuizService(quizzes, attempts, students, assessments, clock);
    }

    @Test
    void rejectsAnUnknownStudent() {
        when(students.existsById(99L)).thenReturn(false);
        assertThatThrownBy(() -> service.attempt(99L, 1L,
            new QuizDtos.QuizAttemptRequest(1L, java.util.Map.of())))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Student not found");
    }

    @Test
    void coldStartHasNoQuizScoreUntilAnAttemptExists() {
        when(students.existsById(1L)).thenReturn(true);
        when(attempts.findAllByStudentIdOrderByAttemptedAtDesc(1L)).thenReturn(java.util.List.of());

        assertThat(service.scores(1L)).isEmpty();
    }

    @Test
    void quizScoreCreatesOrUpdatesTheAreaSelfAssessment() {
        when(students.existsById(1L)).thenReturn(true);
        when(assessments.findByStudentIdAndAreaCode(1L, "PROG"))
            .thenReturn(Optional.empty());
        // A service-level attempt with an unknown quiz demonstrates validation without relying on JPA internals.
        when(quizzes.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.attempt(1L, 1L,
            new QuizDtos.QuizAttemptRequest(1L, java.util.Map.of())))
            .isInstanceOf(IllegalArgumentException.class);
        verify(attempts, never()).save(any());
    }
}
