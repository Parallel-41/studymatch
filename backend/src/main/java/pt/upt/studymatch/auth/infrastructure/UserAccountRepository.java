package pt.upt.studymatch.auth.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import pt.upt.studymatch.auth.domain.UserAccount;

import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    /** Expects an e-mail already normalised with {@link UserAccount#normalizeEmail(String)}. */
    Optional<UserAccount> findByEmail(String email);

    Optional<UserAccount> findByStudentId(Long studentId);

    boolean existsByEmail(String email);
}