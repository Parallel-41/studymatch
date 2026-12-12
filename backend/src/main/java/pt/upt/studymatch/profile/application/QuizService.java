package pt.upt.studymatch.profile.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.profile.domain.Quiz;
import pt.upt.studymatch.profile.domain.QuizAttempt;
import pt.upt.studymatch.profile.domain.QuizQuestion;
import pt.upt.studymatch.profile.infrastructure.QuizAttemptRepository;
import pt.upt.studymatch.profile.infrastructure.QuizRepository;
import pt.upt.studymatch.student.application.StudentNotFoundException;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

@Service
@Transactional
public class QuizService {
    public record AttemptResult(long quizId, String areaCode, double score, int correctAnswers, int totalQuestions) {
    }

    public record ScoreView(long quizId, String title, String areaCode, double score, Instant attemptedAt) {
    }

    private final QuizRepository quizzes;
    private final QuizAttemptRepository attempts;
    private final StudentRepository students;
    private final Clock clock;

    public QuizService(QuizRepository quizzes, QuizAttemptRepository attempts,
                       StudentRepository students, Clock clock) {
        this.quizzes = quizzes;
        this.attempts = attempts;
        this.students = students;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Quiz> listQuizzes() {
        return quizzes.findAll();
    }

    @Transactional(readOnly = true)
    public Quiz getQuiz(long id) {
        return quizzes.findById(id).orElseThrow(() -> new QuizNotFoundException(id));
    }

    public AttemptResult attempt(long studentId, long quizId, Map<Long, Long> submittedAnswers) {
        if (!students.existsById(studentId)) throw new StudentNotFoundException(studentId);
        Quiz quiz = quizzes.findById(quizId).orElseThrow(() -> new QuizNotFoundException(quizId));
        Map<Long, Long> answers = submittedAnswers == null ? Map.of() : submittedAnswers;
        int correct = 0;
        for (QuizQuestion question : quiz.getQuestions()) {
            Long selected = answers.get(question.getId());
            if (selected != null && question.getOptions().stream()
                .anyMatch(option -> option.getId().equals(selected) && option.isCorrect())) {
                correct++;
            }
        }
        int total = quiz.getQuestions().size();
        double score = total == 0 ? 0 : Math.round(correct * 10000d / total) / 100d;
        attempts.save(new QuizAttempt(studentId, quizId, score, Instant.now(clock)));
        return new AttemptResult(quizId, quiz.getAreaCode(), score, correct, total);
    }

    @Transactional(readOnly = true)
    public List<ScoreView> scores(long studentId) {
        if (!students.existsById(studentId)) throw new StudentNotFoundException(studentId);
        return attempts.findAllByStudentIdOrderByAttemptedAtDesc(studentId).stream()
            .map(attempt -> {
                Quiz quiz = quizzes.findById(attempt.getQuizId())
                    .orElseThrow(() -> new QuizNotFoundException(attempt.getQuizId()));
                return new ScoreView(quiz.getId(), quiz.getTitle(), quiz.getAreaCode(), attempt.getScore(),
                    attempt.getAttemptedAt());
            }).toList();
    }
}
