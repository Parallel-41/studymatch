package pt.upt.studymatch.grouping.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Optional;

/** One student's rating of a group mate in an accepted formation (#178). It does not change the profile. */
@Entity
@Table(name = "peer_review")
public class PeerReview {

    public static final int MIN_SCORE = 1;
    public static final int MAX_SCORE = 5;
    public static final int MAX_COMMENT_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "formation_id", nullable = false)
    private Long formationId;

    @Column(name = "reviewer_id", nullable = false)
    private Long reviewerId;

    @Column(name = "reviewee_id", nullable = false)
    private Long revieweeId;

    @Column(nullable = false)
    private int score;

    private String comment;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PeerReview() {
        // Required by JPA.
    }

    public PeerReview(GroupFormation formation, long reviewerId, long revieweeId, int score, String comment,
                      Instant createdAt) {
        if (reviewerId == revieweeId) {
            throw new InvalidPeerReviewException("A student cannot review themselves.");
        }
        Optional<Integer> reviewerGroup = formation.groupOf(reviewerId);
        if (reviewerGroup.isEmpty() || !reviewerGroup.equals(formation.groupOf(revieweeId))) {
            throw new InvalidPeerReviewException("Student " + revieweeId + " is not in your group.");
        }
        if (score < MIN_SCORE || score > MAX_SCORE) {
            throw new InvalidPeerReviewException(
                "The score must be from " + MIN_SCORE + " to " + MAX_SCORE + ", got " + score + ".");
        }
        String text = comment == null || comment.isBlank() ? null : comment.trim();
        if (text != null && text.length() > MAX_COMMENT_LENGTH) {
            throw new InvalidPeerReviewException(
                "The comment can have up to " + MAX_COMMENT_LENGTH + " characters.");
        }
        this.formationId = formation.getId();
        this.reviewerId = reviewerId;
        this.revieweeId = revieweeId;
        this.score = score;
        this.comment = text;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getFormationId() {
        return formationId;
    }

    public Long getReviewerId() {
        return reviewerId;
    }

    public Long getRevieweeId() {
        return revieweeId;
    }

    public int getScore() {
        return score;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
