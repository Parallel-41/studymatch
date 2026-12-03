package pt.upt.studymatch.profile.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public class QuizDtos {
    public record QuizOptionDto(Long id, String text) {}
    public record QuizQuestionDto(Long id, String prompt, List<QuizOptionDto> options) {}
    public record QuizDto(Long id, String title, String areaCode, List<QuizQuestionDto> questions) {}
    public record QuizAttemptRequest(Long quizId, Map<Long, Long> answers) {}
    public record QuizAttemptDto(Long quizId, String areaCode, double score, int correctAnswers, int totalQuestions) {}
    public record QuizScoreDto(Long quizId, String title, String areaCode, double score, Instant attemptedAt) {}
}
