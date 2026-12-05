package pt.upt.studymatch.competency.api;

import pt.upt.studymatch.competency.domain.Competency;

public record CompetencyResponse(Long id, String code, String name) {
    public static CompetencyResponse from(Competency competency) {
        return new CompetencyResponse(competency.getId(), competency.getCode(), competency.getName());
    }
}
