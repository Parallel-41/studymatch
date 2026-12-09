package pt.upt.studymatch.auth.application;

import pt.upt.studymatch.auth.domain.UserAccount;

/** Too many wrong passwords in a row; answered with 429 (ADR-0005). */
public class AccountLockedException extends RuntimeException {

    public AccountLockedException() {
        super("Too many failed sign-in attempts. Try again in "
            + UserAccount.LOCK_DURATION.toMinutes() + " minutes.");
    }
}
