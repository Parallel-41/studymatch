package pt.upt.studymatch.profile.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.upt.studymatch.profile.domain.Quiz;
import pt.upt.studymatch.profile.domain.QuizOption;
import pt.upt.studymatch.profile.domain.QuizQuestion;
import pt.upt.studymatch.profile.infrastructure.QuizAttemptRepository;
import pt.upt.studymatch.profile.infrastructure.QuizRepository;
import pt.upt.studymatch.student.application.StudentNotFoundException;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

class QuizServiceTest {
    private QuizRepository quizzes;
    private QuizAttemptRepository attempts;
    private StudentRepository students;
    private QuizService service;

    @BeforeEach
    void setUp() {
        quizzes = mock(QuizRepository.class);
        attempts = mock(QuizAttemptRepository.class);
        students = mock(StudentRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-03T10:15:30Z"), ZoneOffset.UTC);
        service = new QuizService(quizzes, attempts, students, clock);
    }

    @Test
    void rejectsAnUnknownStudent() {
        when(students.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.attempt(99L, 1L, Map.of()))
            .isInstanceOf(StudentNotFoundException.class)
            .hasMessageContaining("Student with id 99");
    }

    @Test
    void rejectsAnUnknownQuiz() {
        when(students.existsById(1L)).thenReturn(true);
        when(quizzes.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.attempt(1L, 99L, Map.of()))
            .isInstanceOf(QuizNotFoundException.class)
            .hasMessageContaining("Quiz with id 99");
        verify(attempts, never()).save(any());
    }

    @Test
    void calculatesTheScoreAndStoresTheAttempt() {
        when(students.existsById(1L)).thenReturn(true);
        Quiz quiz = mock(Quiz.class);
        when(quiz.getAreaCode()).thenReturn("PROG");
        when(quizzes.findById(3L)).thenReturn(Optional.of(quiz));
        QuizQuestion first = question(1L, option(11L, true), option(12L, false));
        QuizQuestion second = question(2L, option(21L, true), option(22L, false));
        when(quiz.getQuestions()).thenReturn(List.of(first, second));

        QuizService.AttemptResult result = service.attempt(1L, 3L, Map.of(1L, 11L, 2L, 22L));

        assertThat(result.quizId()).isEqualTo(3L);
        assertThat(result.areaCode()).isEqualTo("PROG");
        assertThat(result.correctAnswers()).isEqualTo(1);
        assertThat(result.totalQuestions()).isEqualTo(2);
        assertThat(result.score()).isEqualTo(50.0);
        verify(attempts).save(argThat(attempt -> attempt.getQuizId().equals(3L) && attempt.getScore() == 50.0));
    }

    private static QuizQuestion question(long id, QuizOption... options) {
        QuizQuestion question = mock(QuizQuestion.class);
        when(question.getId()).thenReturn(id);
        when(question.getOptions()).thenReturn(List.of(options));
        return question;
    }

    private static QuizOption option(long id, boolean correct) {
        QuizOption option = mock(QuizOption.class);
        when(option.getId()).thenReturn(id);
        when(option.isCorrect()).thenReturn(correct);
        return option;
    }
}
