package pt.upt.studymatch.auth.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import pt.upt.studymatch.auth.domain.AuthSession;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.auth.domain.UserAccount;
import pt.upt.studymatch.auth.infrastructure.AuthSessionRepository;
import pt.upt.studymatch.auth.infrastructure.UserAccountRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");
    private static final Duration SESSION = Duration.ofHours(8);

    private UserAccountRepository accounts;
    private AuthSessionRepository sessions;
    private PasswordEncoder passwordEncoder;
    private AuthService service;
    private UserAccount student;

    @BeforeEach
    void setUp() {
        accounts = mock(UserAccountRepository.class);
        sessions = mock(AuthSessionRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(anyString())).thenReturn("unknown-account-hash");
        service = new AuthService(accounts, sessions, passwordEncoder,
            new AuthProperties(false, SESSION), Clock.fixed(NOW, ZoneOffset.UTC));
        student = new UserAccount("v10.s01@upt.pt", "stored-hash", Role.STUDENT, "Beatriz Almeida", 7L);
        when(accounts.findByEmail("v10.s01@upt.pt")).thenReturn(Optional.of(student));
        when(passwordEncoder.matches("studymatch", "stored-hash")).thenReturn(true);
        when(sessions.save(any(AuthSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void loginStoresOnlyTheHashOfTheTokenAndReturnsTheUser() {
        LoginResult result = service.login("  V10.S01@upt.pt ", "studymatch");

        ArgumentCaptor<AuthSession> saved = ArgumentCaptor.forClass(AuthSession.class);
        verify(sessions).save(saved.capture());
        assertEquals(SessionTokens.hash(result.token()), saved.getValue().getTokenHash());
        assertNotEquals(result.token(), saved.getValue().getTokenHash());
        assertEquals(NOW.plus(SESSION), result.expiresAt());
        assertEquals(Role.STUDENT, result.user().role());
        assertEquals(7L, result.user().studentId());
        verify(sessions).deleteExpired(NOW);
    }

    @Test
    void anUnknownEmailGivesTheSameAnswerAndStillChecksAPassword() {
        InvalidCredentialsException exception = assertThrows(InvalidCredentialsException.class,
            () -> service.login("nobody@upt.pt", "studymatch"));

        assertEquals("Wrong e-mail or password.", exception.getMessage());
        verify(passwordEncoder).matches("studymatch", "unknown-account-hash");
        verify(sessions, never()).save(any());
    }

    /** S6437: the hash for unknown e-mails is made at startup, from a random value, with the real BCrypt encoder. */
    @Test
    void theHashForUnknownEmailsIsARealBcryptHashOfARandomValueMadeAtStartup() {
        PasswordEncoder bcrypt = spy(new BCryptPasswordEncoder());
        AuthService first = new AuthService(accounts, sessions, bcrypt,
            new AuthProperties(false, SESSION), Clock.fixed(NOW, ZoneOffset.UTC));
        new AuthService(accounts, sessions, bcrypt, new AuthProperties(false, SESSION), Clock.fixed(NOW, ZoneOffset.UTC));

        ArgumentCaptor<String> secrets = ArgumentCaptor.forClass(String.class);
        verify(bcrypt, times(2)).encode(secrets.capture());
        assertNotEquals(secrets.getAllValues().get(0), secrets.getAllValues().get(1));

        assertThrows(InvalidCredentialsException.class, () -> first.login("nobody@upt.pt", "studymatch"));
        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(bcrypt).matches(eq("studymatch"), hash.capture());
        assertTrue(hash.getValue().startsWith("$2a$10$"), "same BCrypt cost as the stored passwords");
        assertTrue(bcrypt.matches(secrets.getAllValues().get(0), hash.getValue()));
    }

    /**
     * ADR-0005 through the service: the answer to the n-th wrong password in a row.
     * Partitions: below the limit (401, counted), the limit (429, locked), while locked (429, not counted).
     * Boundaries: 1, 4/5/6.
     */
    @ParameterizedTest(name = "wrong password {0} -> {1}, counter {2}")
    @CsvSource({
        // attempt, answer of that attempt, counter after it
        "1, 401, 1",
        "4, 401, 4",
        "5, 429, 0",
        "6, 429, 0"
    })
    void theAnswerToAWrongPasswordDependsOnTheFailuresInARow(int attempt, int status, int counter) {
        for (int i = 1; i < attempt; i++) {
            assertThrows(RuntimeException.class, () -> service.login("v10.s01@upt.pt", "wrong"));
        }

        // 401 is InvalidCredentialsException and 429 AccountLockedException in GlobalExceptionHandler
        Class<? extends RuntimeException> expected =
            status == 401 ? InvalidCredentialsException.class : AccountLockedException.class;
        assertThrows(expected, () -> service.login("v10.s01@upt.pt", "wrong"));
        assertEquals(counter, student.getFailedLogins());
        verify(sessions, never()).save(any());
    }

    @Test
    void theFifthWrongPasswordLocksTheAccountAndThenEvenTheRightOneIsRefused() {
        for (int i = 1; i < UserAccount.MAX_FAILED_LOGINS; i++) {
            assertThrows(InvalidCredentialsException.class, () -> service.login("v10.s01@upt.pt", "wrong"));
        }
        assertThrows(AccountLockedException.class, () -> service.login("v10.s01@upt.pt", "wrong"));

        assertThrows(AccountLockedException.class, () -> service.login("v10.s01@upt.pt", "studymatch"));
        verify(sessions, never()).save(any());
    }

    @Test
    void aValidTokenGivesItsUser() {
        AuthSession session = new AuthSession(student, SessionTokens.hash("token"), NOW.minusSeconds(60), NOW.plusSeconds(60));
        when(sessions.findByTokenHash(SessionTokens.hash("token"))).thenReturn(Optional.of(session));

        Optional<AuthenticatedUser> user = service.authenticate("token");

        assertTrue(user.isPresent());
        assertEquals("v10.s01@upt.pt", user.get().email());
    }

    @Test
    void anExpiredTokenIsRefused() {
        AuthSession expired = new AuthSession(student, SessionTokens.hash("old"), NOW.minus(SESSION), NOW);
        when(sessions.findByTokenHash(SessionTokens.hash("old"))).thenReturn(Optional.of(expired));

        assertFalse(service.authenticate("old").isPresent());
    }

    @Test
    void aMissingOrUnknownTokenIsRefused() {
        when(sessions.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertFalse(service.authenticate(null).isPresent());
        assertFalse(service.authenticate(" ").isPresent());
        assertFalse(service.authenticate("unknown").isPresent());
    }

    @Test
    void logoutDeletesTheSessionByTheHashOfItsToken() {
        service.logout("token");

        verify(sessions).deleteByTokenHash(SessionTokens.hash("token"));
    }

    @Test
    void logoutWithoutATokenDoesNothing() {
        AuthSessionRepository untouched = mock(AuthSessionRepository.class);
        new AuthService(accounts, untouched, passwordEncoder, new AuthProperties(false, SESSION),
            Clock.fixed(NOW, ZoneOffset.UTC)).logout(" ");

        verifyNoInteractions(untouched);
    }
}
