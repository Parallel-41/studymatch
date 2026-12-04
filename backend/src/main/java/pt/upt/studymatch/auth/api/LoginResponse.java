package pt.upt.studymatch.auth.api;

import pt.upt.studymatch.auth.application.LoginResult;

import java.time.Instant;

/** Send {@code token} as {@code Authorization: Bearer <token>} until {@code expiresAt}. */
public record LoginResponse(String token, Instant expiresAt, UserResponse user) {

    static LoginResponse from(LoginResult result) {
        return new LoginResponse(result.token(), result.expiresAt(), UserResponse.from(result.user()));
    }
}
