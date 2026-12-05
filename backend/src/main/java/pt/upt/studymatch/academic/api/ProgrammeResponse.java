package pt.upt.studymatch.academic.api;

import pt.upt.studymatch.academic.domain.DegreeProgram;

public record ProgrammeResponse(Long id, String code, String name) {
    public static ProgrammeResponse from(DegreeProgram programme) {
        return new ProgrammeResponse(programme.getId(), programme.getCode(), programme.getName());
    }
}
