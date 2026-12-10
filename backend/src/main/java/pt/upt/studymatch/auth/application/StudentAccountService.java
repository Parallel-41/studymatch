package pt.upt.studymatch.auth.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.auth.domain.UserAccount;
import pt.upt.studymatch.auth.infrastructure.UserAccountRepository;
import pt.upt.studymatch.student.application.DuplicateStudentException;
import pt.upt.studymatch.student.domain.Student;

@Service
public class StudentAccountService {

    private static final String DEFAULT_STUDENT_PASSWORD = "studymatch";

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    public StudentAccountService(
        UserAccountRepository userAccountRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserAccount createForStudent(Student student) {
        if (student.getId() == null) {
            throw new IllegalArgumentException("Student must be persisted before creating an account.");
        }
        String normalizedEmail = UserAccount.normalizeEmail(student.getEmail());
        if (userAccountRepository.existsByEmail(normalizedEmail)
            || userAccountRepository.findByStudentId(student.getId()).isPresent()) {
            throw new DuplicateStudentException();
        }

        String passwordHash = passwordEncoder.encode(DEFAULT_STUDENT_PASSWORD);
        UserAccount account = new UserAccount(
            normalizedEmail,
            passwordHash,
            Role.STUDENT,
            student.getName(),
            student.getId()
        );
        return userAccountRepository.save(account);
    }

    @Transactional
    public void syncWithStudent(Student student) {
        if (student.getId() == null) {
            return;
        }
        String normalizedEmail = UserAccount.normalizeEmail(student.getEmail());
        userAccountRepository.findByStudentId(student.getId()).ifPresent(account -> {
            if (!account.getEmail().equals(normalizedEmail)) {
                if (userAccountRepository.existsByEmail(normalizedEmail)) {
                    throw new DuplicateStudentException();
                }
                account.updateEmail(normalizedEmail);
            }
            if (!account.getDisplayName().equals(student.getName().trim())) {
                account.updateDisplayName(student.getName());
            }
        });
    }
}