package pt.upt.studymatch.grouping.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.application.AuthenticationRequiredException;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.infrastructure.GroupingConstraintRepository;
import pt.upt.studymatch.grouping.infrastructure.GroupingContextRepository;
import pt.upt.studymatch.student.application.StudentNotFoundException;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.apart;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.together;

@ExtendWith(MockitoExtension.class)
class GroupingContextServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-28T10:00:00Z"), ZoneOffset.UTC);
    private static final AuthenticatedUser TEACHER_1 =
        new AuthenticatedUser(2L, "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null);

    @Mock
    private GroupingContextRepository contextRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private GroupingConstraintRepository constraintRepository;

    private GroupingContextService service;

    @BeforeEach
    void setUp() {
        service = new GroupingContextService(contextRepository, studentRepository, constraintRepository, CLOCK);
    }

    private static GroupingContext context(long id) {
        GroupingContext context = new GroupingContext("Project teams", null, null, 2L, CLOCK);
        ReflectionTestUtils.setField(context, "id", id);
        return context;
    }

    private static Student student(long id) {
        Student student = mock(Student.class);
        when(student.getId()).thenReturn(id);
        return student;
    }

    @Test
    void createsContextWithTheClockMomentAndAuthenticatedOwner() {
        when(contextRepository.save(any(GroupingContext.class))).thenAnswer(call -> call.getArgument(0));

        GroupingContext created = service.create("Project teams", "Semester project", null, TEACHER_1);

        assertEquals("Project teams", created.getName());
        assertEquals(2L, created.getOwnerAccountId());
        assertEquals(Instant.parse("2026-11-28T10:00:00Z"), created.getCreatedAt());
        assertTrue(created.getStudentIds().isEmpty());
    }

    @Test
    void unauthenticatedCallsAreRejected() {
        assertThrows(AuthenticationRequiredException.class, () -> service.create("Project", null, null, null));
        assertThrows(AuthenticationRequiredException.class, () -> service.findAll(null));
        assertThrows(AuthenticationRequiredException.class, () -> service.findById(1L, null));
    }

    @Test
    void unknownContextGivesNotFound() {
        when(contextRepository.findWithStudentIdsById(99L)).thenReturn(Optional.empty());

        assertThrows(GroupingContextNotFoundException.class, () -> service.findById(99L, TEACHER_1));
    }

    @Test
    void replacesParticipantsWhenAllStudentsExist() {
        when(contextRepository.findWithStudentIdsById(1L)).thenReturn(Optional.of(context(1L)));
        List<Student> students = List.of(student(3L), student(1L));
        when(studentRepository.findAllById(List.of(3L, 1L))).thenReturn(students);
        when(constraintRepository.findAllByContextIdOrderByIdAsc(1L)).thenReturn(List.of());

        GroupingContext updated = service.replaceParticipants(1L, List.of(3L, 1L), TEACHER_1);

        assertEquals(List.of(1L, 3L), updated.getStudentIds());
        verify(constraintRepository, never()).deleteAll(any());
    }

    @Test
    void replacesParticipantsDeletesConstraintsOfRemovedStudents() {
        when(contextRepository.findWithStudentIdsById(1L)).thenReturn(Optional.of(context(1L)));
        List<Student> students = List.of(student(1L), student(2L));
        when(studentRepository.findAllById(List.of(1L, 2L))).thenReturn(students);

        GroupingConstraint validRule = new GroupingConstraint(1L, together(1L, 2L));
        GroupingConstraint orphanedRule = new GroupingConstraint(1L, apart(2L, 3L));
        when(constraintRepository.findAllByContextIdOrderByIdAsc(1L)).thenReturn(List.of(validRule, orphanedRule));

        service.replaceParticipants(1L, List.of(1L, 2L), TEACHER_1);

        verify(constraintRepository).deleteAll(List.of(orphanedRule));
    }

    @Test
    void unknownStudentGivesNotFoundWithItsId() {
        when(contextRepository.findWithStudentIdsById(1L)).thenReturn(Optional.of(context(1L)));
        List<Student> students = List.of(student(1L));
        when(studentRepository.findAllById(List.of(1L, 42L))).thenReturn(students);

        StudentNotFoundException error = assertThrows(
            StudentNotFoundException.class,
            () -> service.replaceParticipants(1L, List.of(1L, 42L), TEACHER_1)
        );

        assertTrue(error.getMessage().contains("42"));
        verify(constraintRepository, never()).deleteAll(any());
    }

    @Test
    void duplicatedStudentIsRejectedBeforeQueryingStudents() {
        when(contextRepository.findWithStudentIdsById(1L)).thenReturn(Optional.of(context(1L)));

        assertThrows(IllegalArgumentException.class, () -> service.replaceParticipants(1L, List.of(2L, 2L), TEACHER_1));
        verify(studentRepository, never()).findAllById(any());
    }

    @Test
    void participantsOfUnknownContextGiveNotFound() {
        when(contextRepository.findWithStudentIdsById(7L)).thenReturn(Optional.empty());

        assertThrows(GroupingContextNotFoundException.class, () -> service.replaceParticipants(7L, List.of(1L), TEACHER_1));
    }
}
