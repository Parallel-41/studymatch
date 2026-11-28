package pt.upt.studymatch.grouping.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.grouping.domain.GroupingContext;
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

@ExtendWith(MockitoExtension.class)
class GroupingContextServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-28T10:00:00Z"), ZoneOffset.UTC);

    @Mock
    private GroupingContextRepository contextRepository;

    @Mock
    private StudentRepository studentRepository;

    private GroupingContextService service;

    @BeforeEach
    void setUp() {
        service = new GroupingContextService(contextRepository, studentRepository, CLOCK);
    }

    private static GroupingContext context(long id) {
        GroupingContext context = new GroupingContext("Project teams", null, null, CLOCK);
        ReflectionTestUtils.setField(context, "id", id);
        return context;
    }

    private static Student student(long id) {
        Student student = mock(Student.class);
        when(student.getId()).thenReturn(id);
        return student;
    }

    @Test
    void createsContextWithTheClockMoment() {
        when(contextRepository.save(any(GroupingContext.class))).thenAnswer(call -> call.getArgument(0));

        GroupingContext created = service.create("Project teams", "Semester project");

        assertEquals("Project teams", created.getName());
        assertEquals(Instant.parse("2026-11-28T10:00:00Z"), created.getCreatedAt());
        assertTrue(created.getStudentIds().isEmpty());
    }

    @Test
    void unknownContextGivesNotFound() {
        when(contextRepository.findWithStudentIdsById(99L)).thenReturn(Optional.empty());

        assertThrows(GroupingContextNotFoundException.class, () -> service.findById(99L));
    }

    @Test
    void replacesParticipantsWhenAllStudentsExist() {
        when(contextRepository.findWithStudentIdsById(1L)).thenReturn(Optional.of(context(1L)));
        List<Student> students = List.of(student(3L), student(1L));
        when(studentRepository.findAllById(List.of(3L, 1L))).thenReturn(students);

        GroupingContext updated = service.replaceParticipants(1L, List.of(3L, 1L));

        assertEquals(List.of(1L, 3L), updated.getStudentIds());
    }

    @Test
    void unknownStudentGivesNotFoundWithItsId() {
        when(contextRepository.findWithStudentIdsById(1L)).thenReturn(Optional.of(context(1L)));
        List<Student> students = List.of(student(1L));
        when(studentRepository.findAllById(List.of(1L, 42L))).thenReturn(students);

        StudentNotFoundException error = assertThrows(
            StudentNotFoundException.class,
            () -> service.replaceParticipants(1L, List.of(1L, 42L))
        );

        assertTrue(error.getMessage().contains("42"));
    }

    @Test
    void duplicatedStudentIsRejectedBeforeQueryingStudents() {
        when(contextRepository.findWithStudentIdsById(1L)).thenReturn(Optional.of(context(1L)));

        assertThrows(IllegalArgumentException.class, () -> service.replaceParticipants(1L, List.of(2L, 2L)));
        verify(studentRepository, never()).findAllById(any());
    }

    @Test
    void participantsOfUnknownContextGiveNotFound() {
        when(contextRepository.findWithStudentIdsById(7L)).thenReturn(Optional.empty());

        assertThrows(GroupingContextNotFoundException.class, () -> service.replaceParticipants(7L, List.of(1L)));
    }
}
