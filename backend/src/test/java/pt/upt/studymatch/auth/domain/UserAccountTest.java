package pt.upt.studymatch.auth.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserAccountTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

    @Test
    void emailIsStoredTrimmedAndInLowerCase() {
        UserAccount account = new UserAccount("  Admin@UPT.pt ", "hash", Role.ADMIN, " Demo Admin ", null);

        assertEquals("admin@upt.pt", account.getEmail());
        assertEquals("Demo Admin", account.getDisplayName());
    }

    /** Equivalence partitions of the role/student rule: a student account needs a student, the others must not. */
    @ParameterizedTest(name = "{0} with student {1} -> valid {2}")
    @CsvSource(nullValues = "null", value = {
        "STUDENT, 7,    true",
        "STUDENT, null, false",
        "TEACHER, null, true",
        "TEACHER, 7,    false",
        "ADMIN,   null, true",
        "ADMIN,   7,    false"
    })
    void onlyStudentAccountsAreLinkedToAStudent(Role role, Long studentId, boolean valid) {
        if (valid) {
            assertDoesNotThrow(() -> new UserAccount("a@upt.pt", "hash", role, "A", studentId));
        } else {
            assertThrows(IllegalArgumentException.class,
                () -> new UserAccount("a@upt.pt", "hash", role, "A", studentId));
        }
    }

    @Test
    void blankEmailIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new UserAccount(" ", "hash", Role.ADMIN, "A", null));
    }

    /**
     * ADR-0005, brute force: wrong passwords in a row, all at the same instant.
     *
     * <p>Partitions: below the limit (0–4: no lock, the counter keeps the failures); the limit (5: locked for
     * 5 minutes, the counter starts again); above the limit (6: a failure while locked does not move the end of
     * the lock and counts as the first of the next 5). Boundaries: 0, 4/5/6.
     */
    @ParameterizedTest(name = "{0} failures -> locked {1}, counter {2}")
    @CsvSource({
        // failures, locked, counter after
        "0, false, 0",
        "1, false, 1",
        "4, false, 4",
        "5, true,  0",
        "6, true,  1"
    })
    void failuresInARowLockTheAccountAtTheFifth(int failures, boolean locked, int counter) {
        UserAccount account = admin();
        for (int i = 0; i < failures; i++) {
            account.recordFailedLogin(NOW);
        }

        assertEquals(locked, account.isLocked(NOW));
        assertEquals(counter, account.getFailedLogins());
        assertEquals(locked ? NOW.plus(UserAccount.LOCK_DURATION) : null, account.getLockedUntil());
    }

    /**
     * End of the lock, measured from the 5th failure. Partitions: inside the lock (locked) and after it (free).
     * Boundaries: the instant of the lock, 5 min − 1 ms (last locked instant), 5 min (first free instant),
     * 5 min + 1 ms.
     */
    @ParameterizedTest(name = "{0} after the 5th failure -> locked {1}")
    @CsvSource({
        // time after the 5th failure (ISO-8601), locked
        "PT0S,          true",
        "PT4M59.999S,   true",
        "PT5M,          false",
        "PT5M0.001S,    false"
    })
    void theLockEndsExactlyFiveMinutesAfterTheFifthFailure(Duration elapsed, boolean locked) {
        UserAccount account = admin();
        for (int i = 0; i < UserAccount.MAX_FAILED_LOGINS; i++) {
            account.recordFailedLogin(NOW);
        }

        assertEquals(locked, account.isLocked(NOW.plus(elapsed)));
    }

    @Test
    void aSuccessfulLoginResetsTheCounterAndTheLock() {
        UserAccount account = admin();
        account.recordFailedLogin(NOW);
        account.recordFailedLogin(NOW);

        account.recordSuccessfulLogin();

        assertEquals(0, account.getFailedLogins());
        assertNull(account.getLockedUntil());
    }

    private static UserAccount admin() {
        return new UserAccount("admin@upt.pt", "hash", Role.ADMIN, "Demo Admin", null);
    }
}
