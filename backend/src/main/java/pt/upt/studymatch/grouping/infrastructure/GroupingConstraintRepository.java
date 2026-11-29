package pt.upt.studymatch.grouping.infrastructure;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;

import java.util.List;
import java.util.Optional;

public interface GroupingConstraintRepository extends JpaRepository<GroupingConstraint, Long> {

    /** Ordered by creation id, with studentIds loaded in the same query (no N+1). */
    @EntityGraph(attributePaths = "studentIds")
    List<GroupingConstraint> findAllByContextIdOrderByIdAsc(Long contextId);

    Optional<GroupingConstraint> findByIdAndContextId(Long id, Long contextId);
}
