package pt.upt.studymatch.profile.api;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pt.upt.studymatch.profile.application.QuizService;

@RestController
public class QuizController {
    private final QuizService service;

    public QuizController(QuizService service) {
        this.service = service;
    }

    @GetMapping("/api/quizzes")
    public List<QuizDtos.QuizDto> listQuizzes() {
        return service.listQuizzes();
    }

    @GetMapping("/api/quizzes/{id}")
    public QuizDtos.QuizDto getQuiz(@PathVariable long id) {
        return service.getQuiz(id);
    }

    @PostMapping("/api/students/{studentId}/quiz-attempts")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizDtos.QuizAttemptDto attempt(@PathVariable long studentId,
                                           @RequestBody QuizDtos.QuizAttemptRequest request) {
        if (request.quizId() == null) {
            throw new IllegalArgumentException("quizId is required.");
        }
        return service.attempt(studentId, request.quizId(), request);
    }

    @GetMapping("/api/students/{studentId}/quiz-scores")
    public List<QuizDtos.QuizScoreDto> scores(@PathVariable long studentId) {
        return service.scores(studentId);
    }
}
