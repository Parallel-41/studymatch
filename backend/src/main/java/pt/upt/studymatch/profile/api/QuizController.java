package pt.upt.studymatch.profile.api;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pt.upt.studymatch.profile.application.QuizService;
import pt.upt.studymatch.profile.domain.Quiz;

@RestController
public class QuizController {
    private final QuizService service;

    public QuizController(QuizService service) {
        this.service = service;
    }

    @GetMapping("/api/quizzes")
    public List<QuizDtos.QuizDto> listQuizzes() {
        return service.listQuizzes().stream().map(QuizController::toDto).toList();
    }

    @GetMapping("/api/quizzes/{id}")
    public QuizDtos.QuizDto getQuiz(@PathVariable long id) {
        return toDto(service.getQuiz(id));
    }

    @PostMapping("/api/students/{studentId}/quiz-attempts")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizDtos.QuizAttemptDto attempt(@PathVariable long studentId,
                                           @RequestBody QuizDtos.QuizAttemptRequest request) {
        if (request.quizId() == null) {
            throw new IllegalArgumentException("quizId is required.");
        }
        QuizService.AttemptResult result = service.attempt(studentId, request.quizId(), request.answers());
        return new QuizDtos.QuizAttemptDto(result.quizId(), result.areaCode(), result.score(),
            result.correctAnswers(), result.totalQuestions());
    }

    @GetMapping("/api/students/{studentId}/quiz-scores")
    public List<QuizDtos.QuizScoreDto> scores(@PathVariable long studentId) {
        return service.scores(studentId).stream()
            .map(score -> new QuizDtos.QuizScoreDto(score.quizId(), score.title(), score.areaCode(), score.score(),
                score.attemptedAt()))
            .toList();
    }

    private static QuizDtos.QuizDto toDto(Quiz quiz) {
        return new QuizDtos.QuizDto(quiz.getId(), quiz.getTitle(), quiz.getAreaCode(), quiz.getQuestions().stream()
            .map(question -> new QuizDtos.QuizQuestionDto(question.getId(), question.getPrompt(),
                question.getOptions().stream()
                    .map(option -> new QuizDtos.QuizOptionDto(option.getId(), option.getText()))
                    .toList()))
            .toList());
    }
}
