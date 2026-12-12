package pt.upt.studymatch.profile.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "quiz_attempt")
public class QuizAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "quiz_id", nullable = false)
    private Long quizId;

    @Column(nullable = false)
    private double score;

    @Column(name = "attempted_at", nullable = false)
    private Instant attemptedAt;

    protected QuizAttempt() {}

    public QuizAttempt(Long studentId, Long quizId, double score, Instant attemptedAt) {
        this.studentId = studentId;
        this.quizId = quizId;
        this.score = score;
        this.attemptedAt = attemptedAt;
    }

    public Long getId() { return id; }
    public Long getQuizId() { return quizId; }
    public double getScore() { return score; }
    public Instant getAttemptedAt() { return attemptedAt; }
}
