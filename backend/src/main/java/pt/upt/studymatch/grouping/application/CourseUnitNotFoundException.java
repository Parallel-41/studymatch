package pt.upt.studymatch.grouping.application;

/** Raised when a grouping context references an unknown course unit (404). */
public class CourseUnitNotFoundException extends RuntimeException {

    public CourseUnitNotFoundException(Long id) {
        super("Course unit with id " + id + " not found");
    }
}
