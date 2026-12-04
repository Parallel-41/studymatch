package pt.upt.studymatch.auth.application;

/** Wrong e-mail or password. The message never says which of the two was wrong. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Wrong e-mail or password.");
    }
}
