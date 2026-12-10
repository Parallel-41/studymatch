package pt.upt.studymatch.academic.api;

import pt.upt.studymatch.academic.domain.Teacher;

public record TeacherResponse(Long id, String name, String email) {
    public static TeacherResponse from(Teacher teacher) {
        return new TeacherResponse(teacher.getId(), teacher.getName(), teacher.getEmail());
    }
}
