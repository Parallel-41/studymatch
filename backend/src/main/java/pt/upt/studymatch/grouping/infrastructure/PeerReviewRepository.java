package pt.upt.studymatch.grouping.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pt.upt.studymatch.grouping.domain.PeerReview;

import java.util.List;

public interface PeerReviewRepository extends JpaRepository<PeerReview, Long> {

    boolean existsByFormationIdAndReviewerIdAndRevieweeId(Long formationId, Long reviewerId, Long revieweeId);

    List<PeerReview> findAllByReviewerIdOrderByCreatedAtDescIdDesc(Long reviewerId);

    /** Per reviewed student of the context's formations: id, average score and number of reviews. */
    @Query("""
        select r.revieweeId, avg(r.score), count(r) from PeerReview r
        where r.formationId in (select f.id from GroupFormation f where f.contextId = :contextId)
        group by r.revieweeId
        """)
    List<Object[]> summaryOfContext(Long contextId);
}
