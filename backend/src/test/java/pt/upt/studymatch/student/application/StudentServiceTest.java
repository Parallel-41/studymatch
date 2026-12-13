package pt.upt.studymatch.student.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.academic.infrastructure.DegreeProgramRepository;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.auth.domain.UserAccount;
import pt.upt.studymatch.auth.infrastructure.UserAccountRepository;
import pt.upt.studymatch.student.application.StudentService.CreatedStudent;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private DegreeProgramRepository degreeProgramRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private StudentService studentService;
    private DegreeProgram degreeProgram;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
            Instant.parse("2026-10-19T09:00:00Z"),
            ZoneOffset.UTC
        );
        studentService = new StudentService(
            studentRepository,
            degreeProgramRepository,
            userAccountRepository,
            passwordEncoder,
            clock
        );
        degreeProgram = new DegreeProgram("LEI", "Licenciatura em Engenharia Informatica");
    }

    @Test
    void createsStudentAndLinkedAccountWithRandomPassword() {
        when(studentRepository.existsByNumber("2024001")).thenReturn(false);
        when(studentRepository.existsByEmail("joao@example.com")).thenReturn(false);
        when(degreeProgramRepository.findByCode("LEI")).thenReturn(Optional.of(degreeProgram));
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "encoded:" + inv.getArgument(0));
        when(studentRepository.saveAndFlush(any(Student.class)))
            .thenAnswer(invocation -> {
                Student s = invocation.getArgument(0);
                ReflectionTestUtils.setField(s, "id", 42L);
                return s;
            });

        CreatedStudent first = studentService.createWithInitialPassword(
            command("2024001", "joao@example.com", 2024)
        );

        assertNotNull(first.initialPassword());
        assertTrue(first.initialPassword().length() >= 12);
        assertEquals("2024001", first.student().getNumber());
        assertEquals("joao@example.com", first.student().getEmail());

        ArgumentCaptor<UserAccount> accountCaptor = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).save(accountCaptor.capture());
        UserAccount savedAccount = accountCaptor.getValue();
        assertEquals("joao@example.com", savedAccount.getEmail());
        assertNotEquals(first.initialPassword(), savedAccount.getPasswordHash());
        assertTrue(savedAccount.getPasswordHash().startsWith("encoded:"));
        assertEquals(Role.STUDENT, savedAccount.getRole());
        assertEquals(42L, savedAccount.getStudentId());

        when(studentRepository.existsByNumber("2024002")).thenReturn(false);
        when(studentRepository.existsByEmail("ana@example.com")).thenReturn(false);
        when(studentRepository.saveAndFlush(any(Student.class)))
            .thenAnswer(invocation -> {
                Student s = invocation.getArgument(0);
                ReflectionTestUtils.setField(s, "id", 43L);
                return s;
            });

        CreatedStudent second = studentService.createWithInitialPassword(
            command("2024002", "ana@example.com", 2024)
        );
        assertNotEquals(first.initialPassword(), second.initialPassword());
    }

    @Test
    void rejectsDuplicateStudentNumber() {
        when(studentRepository.existsByNumber("2024001")).thenReturn(true);

        assertThrows(
            DuplicateStudentException.class,
            () -> studentService.create(command("2024001", "joao@example.com", 2024))
        );

        verify(studentRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsDuplicateStudentEmail() {
        when(studentRepository.existsByNumber("2024001")).thenReturn(false);
        when(studentRepository.existsByEmail("joao@example.com")).thenReturn(true);

        assertThrows(
            DuplicateStudentException.class,
            () -> studentService.create(command("2024001", "joao@example.com", 2024))
        );

        verify(studentRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsFutureRegistrationYear() {
        when(studentRepository.existsByNumber("2024001")).thenReturn(false);
        when(studentRepository.existsByEmail("joao@example.com")).thenReturn(false);
        when(degreeProgramRepository.findByCode("LEI")).thenReturn(Optional.of(degreeProgram));

        assertThrows(
            IllegalArgumentException.class,
            () -> studentService.create(command("2024001", "joao@example.com", 2027))
        );

        verify(studentRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsUnknownDegreeProgramCode() {
        when(studentRepository.existsByNumber("2024001")).thenReturn(false);
        when(studentRepository.existsByEmail("joao@example.com")).thenReturn(false);
        when(degreeProgramRepository.findByCode("UNKNOWN")).thenReturn(Optional.empty());

        assertThrows(
            IllegalArgumentException.class,
            () -> studentService.create(new StudentCommand(
                "2024001", "Joao Silva", "joao@example.com", 2024, "UNKNOWN"
            ))
        );
    }

    @Test
    void updatesExistingStudentDetailsAndSyncsAccountEmail() {
        Student existing = new Student(
            "OLD-001", "Old Name", "old@example.com", 2023, degreeProgram
        );
        ReflectionTestUtils.setField(existing, "id", 27L);
        UserAccount account = new UserAccount(
            "old@example.com", "hash", Role.STUDENT, "Old Name", 27L
        );

        when(studentRepository.findById(27L)).thenReturn(Optional.of(existing));
        when(studentRepository.existsByNumberAndIdNot("2024001", 27L)).thenReturn(false);
        when(studentRepository.existsByEmailAndIdNot("joao@example.com", 27L)).thenReturn(false);
        when(degreeProgramRepository.findByCode("LEI")).thenReturn(Optional.of(degreeProgram));
        when(studentRepository.saveAndFlush(any(Student.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
        when(userAccountRepository.findByStudentId(27L)).thenReturn(Optional.of(account));

        Student updated = studentService.update(
            27L, command("2024001", "joao@example.com", 2024)
        );

        assertEquals(27L, updated.getId());
        assertEquals("2024001", updated.getNumber());
        assertEquals("joao@example.com", updated.getEmail());
        assertEquals(2024, updated.getRegistrationYear());
        assertEquals("joao@example.com", account.getEmail());
        assertEquals("Joao Silva", account.getDisplayName());
        verify(studentRepository).saveAndFlush(existing);
        verify(userAccountRepository).save(account);
    }

    @Test
    void updateReturns404WhenStudentDoesNotExist() {
        when(studentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
            StudentNotFoundException.class,
            () -> studentService.update(999L, command("2024001", "joao@example.com", 2024))
        );
    }

    private StudentCommand command(String number, String email, Integer year) {
        return new StudentCommand(number, "Joao Silva", email, year, "LEI");
    }

    @Test
    void searchFiltersByNameOrNumberAndYear() {
        Student s1 = new Student("2024001", "Ana Silva", "ana@example.com", 2024, degreeProgram);
        Student s2 = new Student("2023002", "Carlos Costa", "carlos@example.com", 2023, degreeProgram);

        when(studentRepository.findByNameContainingIgnoreCaseOrNumberContainingIgnoreCase("Ana", "Ana"))
            .thenReturn(List.of(s1));

        List<Student> result = studentService.search("Ana", null);
        assertEquals(1, result.size());
        assertEquals("Ana Silva", result.get(0).getName());
    }

    @Test
    void searchReturnsEmptyListWhenNoMatch() {
        when(studentRepository.findByNameContainingIgnoreCaseOrNumberContainingIgnoreCase("Unknown", "Unknown"))
            .thenReturn(List.of());

        List<Student> result = studentService.search("Unknown", null);
        assertEquals(0, result.size());
    }

    @Test
    void searchByNumberReturnsStudent() {
        Student s1 = new Student("2024001", "Ana", "ana@example.com", 2024, degreeProgram);
        when(studentRepository.findByNameContainingIgnoreCaseOrNumberContainingIgnoreCase("2024001", "2024001"))
            .thenReturn(List.of(s1));

        List<Student> result = studentService.search("2024001", null);
        assertEquals(1, result.size());
        assertEquals("2024001", result.get(0).getNumber());
    }

    @Test
    void searchByYearFiltersCorrectly() {
        Student s1 = new Student("2024001", "Ana", "ana@example.com", 2024, degreeProgram);
        Student s2 = new Student("2025001", "Carlos", "carlos@example.com", 2025, degreeProgram);
        when(studentRepository.findAll()).thenReturn(List.of(s1, s2));

        List<Student> result = studentService.search(null, 3);
        assertEquals(1, result.size());
        assertEquals("2024001", result.get(0).getNumber());
    }

    /** #213: academic asks the student feature whether a student exists, and gets the same 404 as a read. */
    @Test
    void requireExistsAcceptsAKnownStudentAndRefusesAnUnknownOne() {
        when(studentRepository.existsById(1L)).thenReturn(true);
        when(studentRepository.existsById(99L)).thenReturn(false);

        studentService.requireExists(1L);
        StudentNotFoundException error = assertThrows(StudentNotFoundException.class, () -> studentService.requireExists(99L));
        assertEquals(new StudentNotFoundException(99L).getMessage(), error.getMessage());
    }
}
