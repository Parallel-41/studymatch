package pt.upt.studymatch.profile.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.common.domain.Level;
import pt.upt.studymatch.competency.infrastructure.CompetencyAreaRepository;
import pt.upt.studymatch.profile.domain.Quiz;
import pt.upt.studymatch.profile.domain.QuizAttempt;
import pt.upt.studymatch.profile.domain.SelfAssessment;
import pt.upt.studymatch.profile.infrastructure.QuizAttemptRepository;
import pt.upt.studymatch.profile.infrastructure.QuizRepository;
import pt.upt.studymatch.profile.infrastructure.SelfAssessmentRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class SelfAssessmentService implements SelfAssessmentProvider {

    private final SelfAssessmentRepository repository;
    private final CompetencyAreaRepository areaRepository;
    private final QuizAttemptRepository quizAttempts;
    private final QuizRepository quizzes;
    private final Clock clock;

    public SelfAssessmentService(SelfAssessmentRepository repository,
                                 CompetencyAreaRepository areaRepository,
                                 QuizAttemptRepository quizAttempts,
                                 QuizRepository quizzes,
                                 Clock clock) {
        this.repository = repository;
        this.areaRepository = areaRepository;
        this.quizAttempts = quizAttempts;
        this.quizzes = quizzes;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @Override
    public Map<String, Level> levelsByArea(long studentId) {
        return repository.findAllByStudentId(studentId).stream()
            .collect(Collectors.toMap(
                SelfAssessment::getAreaCode,
                sa -> new Level(sa.getLevel())
            ));
    }

    @Transactional(readOnly = true)
    @Override
    public Map<String, Level> profileLevelsByArea(long studentId) {
        Map<String, Level> profileLevels = new HashMap<>(levelsByArea(studentId));
        List<QuizAttempt> attempts = quizAttempts.findAllByStudentIdOrderByAttemptedAtDesc(studentId);
        if (attempts.isEmpty()) return Map.copyOf(profileLevels);

        List<Long> quizIds = attempts.stream().map(QuizAttempt::getQuizId).distinct().toList();
        Map<Long, Quiz> quizzesById = quizzes.findAllById(quizIds).stream()
            .collect(Collectors.toMap(Quiz::getId, Function.identity()));
        Map<String, Double> bestScoresByArea = new HashMap<>();
        for (QuizAttempt attempt : attempts) {
            Quiz quiz = quizzesById.get(attempt.getQuizId());
            if (quiz == null) throw new IllegalStateException("Quiz not found for stored attempt: " + attempt.getQuizId());
            bestScoresByArea.merge(quiz.getAreaCode(), attempt.getScore(), Math::max);
        }

        bestScoresByArea.forEach((area, bestScore) -> {
            Level selfAssessment = profileLevels.get(area);
            double level = selfAssessment == null
                ? bestScore
                : 0.4 * selfAssessment.value() + 0.6 * bestScore;
            profileLevels.put(area, new Level(level));
        });
        return Map.copyOf(profileLevels);
    }

    public void saveSelfAssessments(long studentId, Map<String, Double> levels) {
        levels.forEach((area, value) -> {
            // Validar contra la base de datos real usando el método que acabas de crear
            if (!areaRepository.existsByCode(area)) {
                throw new IllegalArgumentException("Área desconocida: " + area);
            }
            if (value == null || value < 0 || value > 100) {
                throw new IllegalArgumentException("Nivel fuera de rango (0-100) para el área: " + area);
            }

            // Usar el Clock inyectado para generar la fecha de forma estable
            repository.findByStudentIdAndAreaCode(studentId, area).ifPresentOrElse(
                existing -> existing.updateLevel(value, LocalDate.now(clock)),
                () -> repository.save(new SelfAssessment(studentId, area, value, LocalDate.now(clock)))
            );
        });
    }
}
