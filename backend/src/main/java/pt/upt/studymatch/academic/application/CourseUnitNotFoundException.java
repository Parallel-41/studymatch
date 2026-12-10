package pt.upt.studymatch.academic.application;

public class CourseUnitNotFoundException extends RuntimeException {

    public CourseUnitNotFoundException(Long id) {
        super("Course unit with id " + id + " not found");
    }
}
