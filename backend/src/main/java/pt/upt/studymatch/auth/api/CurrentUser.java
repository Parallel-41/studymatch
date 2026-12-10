package pt.upt.studymatch.auth.api;

import jakarta.servlet.http.HttpServletRequest;
import pt.upt.studymatch.auth.application.AuthenticatedUser;

import java.util.Optional;

/**
 * The user that {@link AuthFilter} found for this request. Empty while {@code studymatch.security.enabled} is
 * false; #173 uses it for the access rules per role.
 */
public final class CurrentUser {

    static final String ATTRIBUTE = "studymatch.user";

    private CurrentUser() {
    }

    public static Optional<AuthenticatedUser> from(HttpServletRequest request) {
        return request.getAttribute(ATTRIBUTE) instanceof AuthenticatedUser user
            ? Optional.of(user)
            : Optional.empty();
    }
}
