package pt.upt.studymatch.auth.application;

/** Missing, unknown or expired session token. */
public class AuthenticationRequiredException extends RuntimeException {

    public static final String MESSAGE = "Sign in to use this endpoint.";

    public AuthenticationRequiredException() {
        super(MESSAGE);
    }
}
