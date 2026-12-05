package pt.upt.studymatch.competency.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.competency.api.CompetencyAreaRequest;
import pt.upt.studymatch.competency.api.CompetencyRequest;
import pt.upt.studymatch.competency.domain.Competency;
import pt.upt.studymatch.competency.domain.CompetencyArea;
import pt.upt.studymatch.competency.infrastructure.CompetencyAreaRepository;
import pt.upt.studymatch.competency.infrastructure.CompetencyRepository;

/**
 * Admin edits of the competency catalogue (#175). A duplicate code, and changing or deleting a competency that
 * course units still weigh, are refused by the database (unique key and the foreign keys of V7) and answered with 409.
 */
@Service
@Transactional
public class CompetencyAdminService {

    private static final String AREA = "Competency area";
    private static final String COMPETENCY = "Competency";

    private final CompetencyAreaRepository areaRepository;
    private final CompetencyRepository competencyRepository;

    public CompetencyAdminService(CompetencyAreaRepository areaRepository, CompetencyRepository competencyRepository) {
        this.areaRepository = areaRepository;
        this.competencyRepository = competencyRepository;
    }

    public CompetencyArea renameArea(Long id, CompetencyAreaRequest request) {
        CompetencyArea area = areaRepository.findById(id).orElseThrow(() -> new CatalogueEntryNotFoundException(AREA, id));
        area.rename(request.name());
        return areaRepository.saveAndFlush(area);
    }

    public Competency create(CompetencyRequest request) {
        return competencyRepository.saveAndFlush(new Competency(request.code(), request.name(), areaFor(request)));
    }

    public Competency update(Long id, CompetencyRequest request) {
        Competency competency = find(id);
        competency.update(request.code(), request.name(), areaFor(request));
        return competencyRepository.saveAndFlush(competency);
    }

    public void delete(Long id) {
        competencyRepository.delete(find(id));
        competencyRepository.flush();
    }

    private Competency find(Long id) {
        return competencyRepository.findById(id).orElseThrow(() -> new CatalogueEntryNotFoundException(COMPETENCY, id));
    }

    /** The area is part of the body, so an unknown code is invalid data (400). */
    private CompetencyArea areaFor(CompetencyRequest request) {
        return areaRepository.findByCode(request.areaCode().trim())
            .orElseThrow(() -> new IllegalArgumentException("Unknown competency area: " + request.areaCode().trim()));
    }
}
