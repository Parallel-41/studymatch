package pt.upt.studymatch.grouping.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pt.upt.studymatch.grouping.domain.GroupFormation;

import java.util.List;
import java.util.Optional;

public interface GroupFormationRepository extends JpaRepository<GroupFormation, Long> {

    Optional<GroupFormation> findByIdAndContextId(Long id, Long contextId);

    /** The formation the context publishes: the one accepted last (#178). */
    Optional<GroupFormation> findFirstByContextIdAndAcceptedAtIsNotNullOrderByAcceptedAtDescIdDesc(Long contextId);

    /** Accepted formations with this student, newest acceptance first (#192). */
    @Query("""
        select f from GroupFormation f join f.groupOf g
        where key(g) = :studentId and f.acceptedAt is not null
        order by f.acceptedAt desc, f.id desc
        """)
    List<GroupFormation> findAcceptedWithStudent(Long studentId);
}
