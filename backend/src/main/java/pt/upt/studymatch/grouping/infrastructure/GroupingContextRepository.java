package pt.upt.studymatch.grouping.infrastructure;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import pt.upt.studymatch.grouping.domain.GroupingContext;

import java.util.List;
import java.util.Optional;

public interface GroupingContextRepository extends JpaRepository<GroupingContext, Long> {

    /** Newest first, with participants loaded in the same query (no N+1). */
    @EntityGraph(attributePaths = {"studentIds", "courseUnit"})
    List<GroupingContext> findAllByOrderByIdDesc();

    /** Contexts belonging to a single owner teacher, newest first. */
    @EntityGraph(attributePaths = {"studentIds", "courseUnit"})
    List<GroupingContext> findAllByOwnerAccountIdOrderByIdDesc(Long ownerAccountId);

    @EntityGraph(attributePaths = {"studentIds", "courseUnit"})
    Optional<GroupingContext> findWithStudentIdsById(Long id);
}
