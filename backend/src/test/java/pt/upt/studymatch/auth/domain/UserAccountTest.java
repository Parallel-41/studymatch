package pt.upt.studymatch.auth.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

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

    /** Boundary values around the limit of 5: 1 to 4 failures do not lock, the 5th does. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void fewerThanFiveFailuresDoNotLock(int failures) {
        UserAccount account = admin();
        for (int i = 0; i < failures; i++) {
            account.recordFailedLogin(NOW);
        }

        assertFalse(account.isLocked(NOW));
        assertEquals(failures, account.getFailedLogins());
    }

    @Test
    void theFifthFailureInARowLocksForFiveMinutes() {
        UserAccount account = admin();
        for (int i = 0; i < UserAccount.MAX_FAILED_LOGINS; i++) {
            account.recordFailedLogin(NOW);
        }

        assertTrue(account.isLocked(NOW));
        assertTrue(account.isLocked(NOW.plus(UserAccount.LOCK_DURATION).minusMillis(1)));
        assertFalse(account.isLocked(NOW.plus(UserAccount.LOCK_DURATION)));
        assertEquals(0, account.getFailedLogins(), "after the lock the account gets 5 new attempts");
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
