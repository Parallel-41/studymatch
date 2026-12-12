package pt.upt.studymatch.profile.application;

public class QuizNotFoundException extends RuntimeException {

    public QuizNotFoundException(Long id) {
        super("Quiz with id " + id + " not found");
    }
}
