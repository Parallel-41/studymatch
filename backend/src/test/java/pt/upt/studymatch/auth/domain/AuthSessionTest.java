package pt.upt.studymatch.auth.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthSessionTest {

    private static final Instant CREATED = Instant.parse("2026-12-07T10:00:00Z");
    private static final Instant EXPIRES = CREATED.plusSeconds(3600);

    @Test
    void aSessionMustExpireAfterItIsCreated() {
        assertThrows(IllegalArgumentException.class, () -> new AuthSession(account(), "hash", CREATED, CREATED));
        assertThrows(IllegalArgumentException.class,
            () -> new AuthSession(account(), "hash", CREATED, CREATED.minusSeconds(1)));
    }

    @Test
    void aSessionIsValidUntilItsExpiryInstant() {
        AuthSession session = new AuthSession(account(), "hash", CREATED, EXPIRES);

        assertFalse(session.isExpired(EXPIRES.minusMillis(1)));
        assertTrue(session.isExpired(EXPIRES));
        assertTrue(session.isExpired(EXPIRES.plusSeconds(1)));
    }

    private static UserAccount account() {
        return new UserAccount("admin@upt.pt", "hash", Role.ADMIN, "Demo Admin", null);
    }
}
