package pt.upt.studymatch.student.application;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.academic.application.StudentDirectory;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.academic.infrastructure.DegreeProgramRepository;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.auth.domain.UserAccount;
import pt.upt.studymatch.auth.infrastructure.UserAccountRepository;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class StudentService implements StudentDirectory {

    private static final String PASSWORD_CHARS =
        "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#%*+-=";
    private static final int INITIAL_PASSWORD_LENGTH = 16;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final StudentRepository studentRepository;
    private final DegreeProgramRepository degreeProgramRepository;
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public StudentService(
        StudentRepository studentRepository,
        DegreeProgramRepository degreeProgramRepository,
        UserAccountRepository userAccountRepository,
        PasswordEncoder passwordEncoder,
        Clock clock
    ) {
        this.studentRepository = studentRepository;
        this.degreeProgramRepository = degreeProgramRepository;
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public record CreatedStudent(Student student, String initialPassword) {
    }

    public List<Student> findAll() {
        return studentRepository.findAll();
    }

    /** For the academic feature (#213): the same 404 as reading the student. */
    @Override
    public void requireExists(Long studentId) {
        if (!studentRepository.existsById(studentId)) {
            throw new StudentNotFoundException(studentId);
        }
    }

    public Student findById(Long id) {
        return studentRepository.findById(id)
            .orElseThrow(() -> new StudentNotFoundException(id));
    }

    @Transactional
    public Student create(StudentCommand command) {
        return createWithInitialPassword(command).student();
    }

    @Transactional
    public CreatedStudent createWithInitialPassword(StudentCommand command) {
        if (studentRepository.existsByNumber(command.number())
            || studentRepository.existsByEmail(command.email())) {
            throw new DuplicateStudentException();
        }

        DegreeProgram degreeProgram = findDegreeProgram(command.degreeProgramCode());
        Student student = new Student(
            command.number(),
            command.name(),
            command.email(),
            command.registrationYear(),
            degreeProgram
        );
        student.validateFor(clock);
        Student saved = saveHandlingDuplicates(student);

        String rawInitialPassword = generateRandomPassword();
        UserAccount account = new UserAccount(
            saved.getEmail(),
            passwordEncoder.encode(rawInitialPassword),
            Role.STUDENT,
            saved.getName(),
            saved.getId()
        );
        userAccountRepository.save(account);

        return new CreatedStudent(saved, rawInitialPassword);
    }

    @Transactional
    public Student update(Long id, StudentCommand command) {
        Student student = studentRepository.findById(id)
            .orElseThrow(() -> new StudentNotFoundException(id));

        if (studentRepository.existsByNumberAndIdNot(command.number(), id)
            || studentRepository.existsByEmailAndIdNot(command.email(), id)) {
            throw new DuplicateStudentException();
        }

        String previousEmail = student.getEmail();
        DegreeProgram degreeProgram = findDegreeProgram(command.degreeProgramCode());
        student.updateDetails(
            command.number(),
            command.name(),
            command.email(),
            command.registrationYear(),
            degreeProgram,
            clock
        );
        Student updated = saveHandlingDuplicates(student);

        String normalizedNewEmail = UserAccount.normalizeEmail(updated.getEmail());
        String normalizedPreviousEmail = UserAccount.normalizeEmail(previousEmail);
        if (!Objects.equals(normalizedPreviousEmail, normalizedNewEmail)) {
            userAccountRepository.findByStudentId(updated.getId())
                .ifPresent(account -> {
                    account.updateEmail(updated.getEmail());
                    account.updateDisplayName(updated.getName());
                    userAccountRepository.save(account);
                });
        }

        return updated;
    }

    private String generateRandomPassword() {
        StringBuilder sb = new StringBuilder(INITIAL_PASSWORD_LENGTH);
        for (int i = 0; i < INITIAL_PASSWORD_LENGTH; i++) {
            int index = SECURE_RANDOM.nextInt(PASSWORD_CHARS.length());
            sb.append(PASSWORD_CHARS.charAt(index));
        }
        return sb.toString();
    }

    private DegreeProgram findDegreeProgram(String code) {
        return degreeProgramRepository.findByCode(code)
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown degreeProgramCode: " + code
            ));
    }

    private Student saveHandlingDuplicates(Student student) {
        try {
            return studentRepository.saveAndFlush(student);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateStudentException();
        }
    }

    public List<Student> search(String q, Integer year) {
        List<Student> students;
        if (q != null && !q.isBlank()) {
            students = studentRepository.findByNameContainingIgnoreCaseOrNumberContainingIgnoreCase(q, q);
        } else {
            students = studentRepository.findAll();
        }

        if (year != null) {
            return students.stream()
                .filter(student -> student.currentYear(clock) == year)
                .toList();
        }

        return students;
    }
}
