package pt.upt.studymatch.auth.application;

import java.time.Instant;

/** The token is only returned here; the server keeps its hash. */
public record LoginResult(String token, Instant expiresAt, AuthenticatedUser user) {
}
