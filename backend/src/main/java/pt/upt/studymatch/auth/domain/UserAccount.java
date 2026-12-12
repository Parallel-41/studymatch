package pt.upt.studymatch.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

/**
 * An account that can sign in (ADR-0005). The password is only kept as a BCrypt hash.
 * After {@value #MAX_FAILED_LOGINS} wrong passwords in a row the account is locked for {@link #LOCK_DURATION}.
 */
@Entity
@Table(name = "user_account")
public class UserAccount {

    public static final int MAX_FAILED_LOGINS = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(5);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role;

    @Column(name = "display_name", nullable = false, length = 255)
    private String displayName;

    /** Set for student accounts only. */
    @Column(name = "student_id")
    private Long studentId;

    @Column(name = "failed_logins", nullable = false)
    private int failedLogins;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    protected UserAccount() {
        // Required by JPA.
    }

    public UserAccount(String email, String passwordHash, Role role, String displayName, Long studentId) {
        requireText(email, "email");
        requireText(passwordHash, "passwordHash");
        requireText(displayName, "displayName");
        Objects.requireNonNull(role, "role must not be null");
        if ((role == Role.STUDENT) != (studentId != null)) {
            throw new IllegalArgumentException("A student account must be linked to a student; other accounts must not.");
        }
        this.email = normalizeEmail(email);
        this.passwordHash = passwordHash;
        this.role = role;
        this.displayName = displayName.trim();
        this.studentId = studentId;
    }

    /** E-mails are compared without case and surrounding spaces. */
    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** Counts a wrong password; the {@value #MAX_FAILED_LOGINS}th in a row locks the account. */
    public void recordFailedLogin(Instant now) {
        failedLogins++;
        if (failedLogins >= MAX_FAILED_LOGINS) {
            lockedUntil = now.plus(LOCK_DURATION);
            failedLogins = 0;
        }
    }

    public void updateEmail(String newEmail) {
        requireText(newEmail, "email");
        this.email = normalizeEmail(newEmail);
    }

    public void updateDisplayName(String newDisplayName) {
        requireText(newDisplayName, "displayName");
        this.displayName = newDisplayName.trim();
    }

    public void recordSuccessfulLogin() {
        failedLogins = 0;
        lockedUntil = null;
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Long getStudentId() {
        return studentId;
    }

    public int getFailedLogins() {
        return failedLogins;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }
}
