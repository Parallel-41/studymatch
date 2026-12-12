package pt.upt.studymatch.auth.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.auth.domain.AuthSession;
import pt.upt.studymatch.auth.domain.UserAccount;
import pt.upt.studymatch.auth.infrastructure.AuthSessionRepository;
import pt.upt.studymatch.auth.infrastructure.UserAccountRepository;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

/** Sign-in, session check and sign-out (ADR-0005). */
@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserAccountRepository accounts;
    private final AuthSessionRepository sessions;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties properties;
    private final Clock clock;

    /**
     * Hash of a random value made when the service starts and never kept anywhere else (ADR-0005). Checked when
     * the e-mail does not exist, so that an unknown e-mail takes as long to reject as a wrong password and cannot
     * be told apart by the response time. It uses the same encoder, so the same cost, as the stored passwords.
     */
    private final String unknownAccountHash;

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
        this.unknownAccountHash = passwordEncoder.encode(randomSecret());
    }

    private static String randomSecret() {
        byte[] secret = new byte[32];
        RANDOM.nextBytes(secret);
        return Base64.getEncoder().encodeToString(secret);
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
            passwordEncoder.matches(password, unknownAccountHash);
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
