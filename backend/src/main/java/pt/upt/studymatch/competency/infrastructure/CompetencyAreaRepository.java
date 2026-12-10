package pt.upt.studymatch.competency.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import pt.upt.studymatch.competency.domain.CompetencyArea;
import java.util.List;
import java.util.Optional;

public interface CompetencyAreaRepository extends JpaRepository<CompetencyArea, Long> {

    boolean existsByCode(String code);

    Optional<CompetencyArea> findByCode(String code);

    List<CompetencyArea> findAllByOrderByIdAsc();

}
