package pt.upt.studymatch.grouping.application;

import pt.upt.studymatch.grouping.domain.PeerReview;

import java.time.Instant;

/** A review the student made (#178). */
public record PeerReviewView(Long id, Long formationId, Long revieweeId, int score, String comment, Instant createdAt) {

    static PeerReviewView of(PeerReview review) {
        return new PeerReviewView(review.getId(), review.getFormationId(), review.getRevieweeId(), review.getScore(),
            review.getComment(), review.getCreatedAt());
    }
}
