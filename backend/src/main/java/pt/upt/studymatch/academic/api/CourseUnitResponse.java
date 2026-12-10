package pt.upt.studymatch.academic.api;

import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.domain.Teacher;

import java.util.List;

public record CourseUnitResponse(Long id, String code, String name, int curricularYear, int semester, int ects,
                                 String programmeCode, List<Long> teacherIds) {
    public static CourseUnitResponse from(CourseUnit unit) {
        return new CourseUnitResponse(unit.getId(), unit.getCode(), unit.getName(), unit.getCurricularYear(),
            unit.getSemester(), unit.getEcts(), unit.getDegreeProgram().getCode(),
            unit.getTeachers().stream().map(Teacher::getId).toList());
    }
}
