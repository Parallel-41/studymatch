package pt.upt.studymatch.competency.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.academic.application.CourseUnitNotFoundException;
import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.infrastructure.CourseUnitRepository;
import pt.upt.studymatch.competency.api.UnitWeightRequest;
import pt.upt.studymatch.competency.api.UnitWeightResponse;
import pt.upt.studymatch.competency.domain.Competency;
import pt.upt.studymatch.competency.domain.CourseUnitCompetency;
import pt.upt.studymatch.competency.domain.CourseUnitWeight;
import pt.upt.studymatch.competency.infrastructure.CompetencyRepository;
import pt.upt.studymatch.competency.infrastructure.CourseUnitCompetencyRepository;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The competency weights of one course unit, edited by the admin (#175). Validated as in ADR-0003, section 1:
 * every weight in ]0, 1], every competency in the catalogue, each competency once. The profile reads the new
 * weights on its next request (A4: computed, never stored).
 */
@Service
@Transactional
public class CourseUnitWeightService {

    private final CourseUnitRepository courseUnitRepository;
    private final CompetencyRepository competencyRepository;
    private final CourseUnitCompetencyRepository weightRepository;

    public CourseUnitWeightService(CourseUnitRepository courseUnitRepository,
                                   CompetencyRepository competencyRepository,
                                   CourseUnitCompetencyRepository weightRepository) {
        this.courseUnitRepository = courseUnitRepository;
        this.competencyRepository = competencyRepository;
        this.weightRepository = weightRepository;
    }

    @Transactional(readOnly = true)
    public List<UnitWeightResponse> weightsOf(Long courseUnitId) {
        return view(unit(courseUnitId).getCode());
    }

    public List<UnitWeightResponse> replace(Long courseUnitId, UnitWeightRequest request) {
        String unitCode = unit(courseUnitId).getCode();
        Set<String> seen = new HashSet<>();
        List<CourseUnitWeight> weights = request.weights().stream()
            .map(w -> {
                if (!seen.add(w.competencyCode().trim())) {
                    throw new IllegalArgumentException("Competency " + w.competencyCode().trim() + " appears more than once");
                }
                return new CourseUnitWeight(unitCode, w.competencyCode().trim(), w.weight());
            })
            .toList();

        Set<String> unknown = new TreeSet<>(seen);
        competencyRepository.findAllByCodeIn(seen).forEach(c -> unknown.remove(c.getCode()));
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("Unknown competencies: " + unknown);
        }

        weightRepository.deleteByCourseUnitCode(unitCode);
        weightRepository.flush();
        weightRepository.saveAll(weights.stream()
            .map(w -> new CourseUnitCompetency(w.courseUnitCode(), w.competencyCode(), w.weight()))
            .toList());
        return view(unitCode);
    }

    private CourseUnit unit(Long id) {
        return courseUnitRepository.findById(id).orElseThrow(() -> new CourseUnitNotFoundException(id));
    }

    /** In catalogue order. */
    private List<UnitWeightResponse> view(String unitCode) {
        List<CourseUnitCompetency> weights = weightRepository.findByCourseUnitCodeIn(List.of(unitCode));
        Map<String, Competency> competencies = competencyRepository.findAllByCodeIn(
                weights.stream().map(CourseUnitCompetency::getCompetencyCode).collect(Collectors.toSet()))
            .stream().collect(Collectors.toMap(Competency::getCode, Function.identity()));
        return weights.stream()
            .sorted(Comparator.comparing(w -> competencies.get(w.getCompetencyCode()).getId()))
            .map(w -> {
                Competency c = competencies.get(w.getCompetencyCode());
                return new UnitWeightResponse(c.getCode(), c.getName(), c.getArea().getCode(), w.getWeight());
            })
            .toList();
    }
}
