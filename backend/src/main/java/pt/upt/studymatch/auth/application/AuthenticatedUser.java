package pt.upt.studymatch.auth.application;

import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.auth.domain.UserAccount;

/** Who is signed in, as the rest of the backend sees it. {@code studentId} is set for students only. */
public record AuthenticatedUser(Long accountId, String email, String name, Role role, Long studentId) {

    public static AuthenticatedUser from(UserAccount account) {
        return new AuthenticatedUser(
            account.getId(),
            account.getEmail(),
            account.getDisplayName(),
            account.getRole(),
            account.getStudentId()
        );
    }
}
