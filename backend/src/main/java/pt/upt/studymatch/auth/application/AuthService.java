package pt.upt.studymatch.auth.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.auth.domain.AuthSession;
import pt.upt.studymatch.auth.domain.UserAccount;
import pt.upt.studymatch.auth.infrastructure.AuthSessionRepository;
import pt.upt.studymatch.auth.infrastructure.UserAccountRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/** Sign-in, session check and sign-out (ADR-0005). */
@Service
public class AuthService {

    /**
     * BCrypt hash of a random value nobody knows. Checked when the e-mail does not exist, so that an unknown
     * e-mail takes as long to reject as a wrong password and cannot be told apart by the response time.
     */
    static final String UNKNOWN_ACCOUNT_HASH = "$2a$10$Uaj.OOLFx2evUFuG/yfvm.vloPEfCCSBhAJltoMERYJlbeuqu7U22";

    private final UserAccountRepository accounts;
    private final AuthSessionRepository sessions;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties properties;
    private final Clock clock;

    public AuthService(
        UserAccountRepository accounts,
        AuthSessionRepository sessions,
        PasswordEncoder passwordEncoder,
        AuthProperties properties,
        Clock clock
    ) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Starts a session. Wrong passwords are counted even though the call fails, so the transaction is not rolled
     * back for the sign-in exceptions.
     */
    @Transactional(noRollbackFor = {InvalidCredentialsException.class, AccountLockedException.class})
    public LoginResult login(String email, String password) {
        Instant now = clock.instant();
        Optional<UserAccount> found = accounts.findByEmail(UserAccount.normalizeEmail(email));
        if (found.isEmpty()) {
            passwordEncoder.matches(password, UNKNOWN_ACCOUNT_HASH);
            throw new InvalidCredentialsException();
        }

        UserAccount account = found.get();
        if (account.isLocked(now)) {
            throw new AccountLockedException();
        }
        if (!passwordEncoder.matches(password, account.getPasswordHash())) {
            account.recordFailedLogin(now);
            if (account.isLocked(now)) {
                throw new AccountLockedException();
            }
            throw new InvalidCredentialsException();
        }

        account.recordSuccessfulLogin();
        sessions.deleteExpired(now);
        String token = SessionTokens.newToken();
        Instant expiresAt = now.plus(properties.sessionDuration());
        sessions.save(new AuthSession(account, SessionTokens.hash(token), now, expiresAt));
        return new LoginResult(token, expiresAt, AuthenticatedUser.from(account));
    }

    /** The signed-in user for a token, or empty when the token is missing, unknown or expired. */
    @Transactional(readOnly = true)
    public Optional<AuthenticatedUser> authenticate(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        return sessions.findByTokenHash(SessionTokens.hash(token))
            .filter(session -> !session.isExpired(now))
            .map(session -> AuthenticatedUser.from(session.getAccount()));
    }

    /** Ends the session of this token. Signing out twice is not an error. */
    @Transactional
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            sessions.deleteByTokenHash(SessionTokens.hash(token));
        }
    }
}
