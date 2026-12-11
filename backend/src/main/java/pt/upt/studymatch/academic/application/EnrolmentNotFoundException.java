package pt.upt.studymatch.academic.application;

public class EnrolmentNotFoundException extends RuntimeException {
    public EnrolmentNotFoundException(Long id) {
        super("Enrolment with id " + id + " not found");
    }
}
