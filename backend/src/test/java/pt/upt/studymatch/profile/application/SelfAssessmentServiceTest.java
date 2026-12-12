package pt.upt.studymatch.profile.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pt.upt.studymatch.competency.infrastructure.CompetencyAreaRepository;
import pt.upt.studymatch.profile.domain.Quiz;
import pt.upt.studymatch.profile.domain.QuizAttempt;
import pt.upt.studymatch.profile.domain.SelfAssessment;
import pt.upt.studymatch.profile.infrastructure.QuizAttemptRepository;
import pt.upt.studymatch.profile.infrastructure.QuizRepository;
import pt.upt.studymatch.profile.infrastructure.SelfAssessmentRepository;

class SelfAssessmentServiceTest {

    private SelfAssessmentService service;
    private SelfAssessmentRepository repository;
    private CompetencyAreaRepository areaRepository;
    private QuizAttemptRepository quizAttempts;
    private QuizRepository quizzes;
    private Clock clock;

    @BeforeEach
    void setUp() {
        // Simulamos las dependencias
        repository = mock(SelfAssessmentRepository.class);
        areaRepository = mock(CompetencyAreaRepository.class);
        quizAttempts = mock(QuizAttemptRepository.class);
        quizzes = mock(QuizRepository.class);

        // Reloj fijo para que los tests sean deterministas
        clock = Clock.fixed(Instant.parse("2026-10-20T10:00:00Z"), ZoneId.of("UTC"));

        // Enseñamos al mock a reconocer las áreas de los tests
        when(areaRepository.existsByCode("PROG")).thenReturn(true);
        when(areaRepository.existsByCode("DB")).thenReturn(true);
        when(areaRepository.existsByCode("FÍSICA")).thenReturn(false);

        service = new SelfAssessmentService(repository, areaRepository, quizAttempts, quizzes, clock);
    }

    @Test
    void profileUsesTheBestQuizScoreWithoutChangingTheEnteredSelfAssessment() {
        SelfAssessment selfAssessment = new SelfAssessment(1L, "PROG", 50.0, LocalDate.now(clock));
        when(repository.findAllByStudentId(1L)).thenReturn(List.of(selfAssessment));
        when(quizAttempts.findAllByStudentIdOrderByAttemptedAtDesc(1L)).thenReturn(List.of(
            new QuizAttempt(1L, 1L, 80.0, Instant.now(clock)),
            new QuizAttempt(1L, 2L, 100.0, Instant.now(clock))
        ));
        Quiz firstQuiz = quiz(1L);
        Quiz retakeQuiz = quiz(2L);
        when(quizzes.findAllById(List.of(1L, 2L))).thenReturn(List.of(firstQuiz, retakeQuiz));

        assertThat(service.levelsByArea(1L).get("PROG").value()).isEqualTo(50.0);
        assertThat(service.profileLevelsByArea(1L).get("PROG").value()).isEqualTo(80.0);
        assertThat(selfAssessment.getLevel()).isEqualTo(50.0);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, 50.5, 100.0})
    void aceptaNivelesValidosYAreasConocidas(double level) {
        Map<String, Double> validData = Map.of("PROG", level, "DB", level);

        // No debería lanzar ninguna excepción
        assertThatCode(() -> service.saveSelfAssessments(1L, validData))
            .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, 100.1})
    void rechazaNivelesFueraDeRango(double invalidLevel) {
        Map<String, Double> invalidData = Map.of("PROG", invalidLevel);

        assertThatThrownBy(() -> service.saveSelfAssessments(1L, invalidData))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Nivel fuera de rango");
    }

    @Test
    void rechazaAreaDesconocida() {
        Map<String, Double> invalidData = Map.of("FÍSICA", 50.0);

        assertThatThrownBy(() -> service.saveSelfAssessments(1L, invalidData))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Área desconocida");
    }

    private static Quiz quiz(long id) {
        Quiz quiz = mock(Quiz.class);
        when(quiz.getId()).thenReturn(id);
        when(quiz.getAreaCode()).thenReturn("PROG");
        return quiz;
    }
}
