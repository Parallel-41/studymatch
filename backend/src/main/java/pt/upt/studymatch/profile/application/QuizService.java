package pt.upt.studymatch.profile.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.profile.api.QuizDtos;
import pt.upt.studymatch.profile.domain.*;
import pt.upt.studymatch.profile.infrastructure.*;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

@Service
@Transactional
public class QuizService {
    private final QuizRepository quizzes;
    private final QuizAttemptRepository attempts;
    private final StudentRepository students;
    private final SelfAssessmentRepository assessments;
    private final Clock clock;

    public QuizService(QuizRepository quizzes, QuizAttemptRepository attempts,
                       StudentRepository students, SelfAssessmentRepository assessments, Clock clock) {
        this.quizzes = quizzes;
        this.attempts = attempts;
        this.students = students;
        this.assessments = assessments;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<QuizDtos.QuizDto> listQuizzes() {
        return quizzes.findAll().stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public QuizDtos.QuizDto getQuiz(long id) {
        return toDto(quizzes.findById(id).orElseThrow(() -> new IllegalArgumentException("Quiz not found: " + id)));
    }

    public QuizDtos.QuizAttemptDto attempt(long studentId, long quizId, QuizDtos.QuizAttemptRequest request) {
        if (!students.existsById(studentId)) throw new IllegalArgumentException("Student not found: " + studentId);
        Quiz quiz = quizzes.findById(quizId).orElseThrow(() -> new IllegalArgumentException("Quiz not found: " + quizId));
        Map<Long, Long> answers = request.answers() == null ? Map.of() : request.answers();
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
        assessments.findByStudentIdAndAreaCode(studentId, quiz.getAreaCode()).ifPresentOrElse(
            assessment -> assessment.updateLevel(score, LocalDate.now(clock)),
            () -> assessments.save(new SelfAssessment(studentId, quiz.getAreaCode(), score, LocalDate.now(clock)))
        );
        return new QuizDtos.QuizAttemptDto(quizId, quiz.getAreaCode(), score, correct, total);
    }

    @Transactional(readOnly = true)
    public List<QuizDtos.QuizScoreDto> scores(long studentId) {
        if (!students.existsById(studentId)) throw new IllegalArgumentException("Student not found: " + studentId);
        return attempts.findAllByStudentIdOrderByAttemptedAtDesc(studentId).stream()
            .map(attempt -> {
                Quiz quiz = quizzes.findById(attempt.getQuizId()).orElseThrow();
                return new QuizDtos.QuizScoreDto(quiz.getId(), quiz.getTitle(), quiz.getAreaCode(), attempt.getScore(), attempt.getAttemptedAt());
            }).toList();
    }

    private QuizDtos.QuizDto toDto(Quiz quiz) {
        return new QuizDtos.QuizDto(quiz.getId(), quiz.getTitle(), quiz.getAreaCode(), quiz.getQuestions().stream()
            .map(question -> new QuizDtos.QuizQuestionDto(question.getId(), question.getPrompt(), question.getOptions().stream()
                .map(option -> new QuizDtos.QuizOptionDto(option.getId(), option.getText())).toList()))
            .toList());
    }
}
