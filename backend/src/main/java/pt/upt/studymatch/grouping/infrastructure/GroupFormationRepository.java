package pt.upt.studymatch.grouping.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import pt.upt.studymatch.grouping.domain.GroupFormation;

import java.util.Optional;

public interface GroupFormationRepository extends JpaRepository<GroupFormation, Long> {

    Optional<GroupFormation> findByIdAndContextId(Long id, Long contextId);
}
