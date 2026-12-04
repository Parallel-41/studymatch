package pt.upt.studymatch.auth.api;

import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.domain.Role;

/** The signed-in user. {@code studentId} is null for admins and teachers. */
public record UserResponse(String email, String name, Role role, Long studentId) {

    static UserResponse from(AuthenticatedUser user) {
        return new UserResponse(user.email(), user.name(), user.role(), user.studentId());
    }
}
