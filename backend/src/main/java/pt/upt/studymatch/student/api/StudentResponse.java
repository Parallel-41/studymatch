package pt.upt.studymatch.student.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import pt.upt.studymatch.student.domain.Student;

import java.time.Clock;

/** Explicit JSON contract for a student, independent of the JPA entity graph. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StudentResponse(
    Long id,
    String number,
    String name,
    String email,
    Integer registrationYear,
    int currentYear,
    DegreeProgramResponse degreeProgram,
    String initialPassword
) {

    public static StudentResponse from(Student student, Clock clock) {
        return new StudentResponse(
            student.getId(),
            student.getNumber(),
            student.getName(),
            student.getEmail(),
            student.getRegistrationYear(),
            student.currentYear(clock),
            new DegreeProgramResponse(
                student.getDegreeProgram().getCode(),
                student.getDegreeProgram().getName()
            ),
            null
        );
    }

    public static StudentResponse created(
        Student student,
        Clock clock,
        String initialPassword
    ) {
        return new StudentResponse(
            student.getId(),
            student.getNumber(),
            student.getName(),
            student.getEmail(),
            student.getRegistrationYear(),
            student.currentYear(clock),
            new DegreeProgramResponse(
                student.getDegreeProgram().getCode(),
                student.getDegreeProgram().getName()
            ),
            initialPassword
        );
    }

    public record DegreeProgramResponse(String code, String name) {
    }
}
