package pt.upt.studymatch.grouping.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import pt.upt.studymatch.grouping.domain.GroupGeneration;

import java.util.List;
import java.util.Optional;

public interface GroupGenerationRepository extends JpaRepository<GroupGeneration, Long> {

    List<GroupGeneration> findByContextIdOrderByGeneratedAtDescIdDesc(Long contextId);

    Optional<GroupGeneration> findByIdAndContextId(Long id, Long contextId);
}
