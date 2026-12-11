package pt.upt.studymatch.grouping.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.domain.MatchingConstraint;
import pt.upt.studymatch.grouping.infrastructure.GroupingConstraintRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.together;

@ExtendWith(MockitoExtension.class)
class GroupingConstraintServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-28T10:00:00Z"), ZoneOffset.UTC);
    private static final AuthenticatedUser TEACHER_1 =
        new AuthenticatedUser(2L, "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null);

    @Mock
    private GroupingContextService contextService;

    @Mock
    private GroupingConstraintRepository constraintRepository;

    private GroupingConstraintService service;

    @BeforeEach
    void setUp() {
        service = new GroupingConstraintService(contextService, constraintRepository);
    }

    private static GroupingContext contextWithParticipants(long id, List<Long> studentIds) {
        GroupingContext context = new GroupingContext("Project teams", null, null, 2L, CLOCK);
        ReflectionTestUtils.setField(context, "id", id);
        context.replaceParticipants(studentIds);
        return context;
    }

    private static GroupingConstraint persistedConstraint(long id, long contextId, MatchingConstraint rule) {
        GroupingConstraint entity = new GroupingConstraint(contextId, rule);
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    @Test
    void addsValidTogetherConstraintForParticipants() {
        when(contextService.findById(1L, TEACHER_1)).thenReturn(contextWithParticipants(1L, List.of(1L, 2L, 3L, 4L)));
        when(constraintRepository.findAllByContextIdOrderByIdAsc(1L)).thenReturn(List.of());
        when(constraintRepository.save(any(GroupingConstraint.class))).thenAnswer(call -> {
            GroupingConstraint saved = call.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });

        GroupingConstraint created = service.add(1L, MatchingConstraint.Type.TOGETHER, List.of(3L, 1L), TEACHER_1);

        assertEquals(10L, created.getId());
        assertEquals(MatchingConstraint.Type.TOGETHER, created.getType());
        assertEquals(List.of(1L, 3L), created.getStudentIds());
    }

    @Test
    void rejectsStudentWhoIsNotAParticipant() {
        when(contextService.findById(1L, TEACHER_1)).thenReturn(contextWithParticipants(1L, List.of(1L, 2L)));
        when(constraintRepository.findAllByContextIdOrderByIdAsc(1L)).thenReturn(List.of());

        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class,
            () -> service.add(1L, MatchingConstraint.Type.APART, List.of(1L, 99L), TEACHER_1)
        );

        assertTrue(error.getMessage().contains("Student 99"));
        verify(constraintRepository, never()).save(any());
    }

    @Test
    void rejectsTogetherConstraintWithMoreThanFiveStudents() {
        when(contextService.findById(1L, TEACHER_1)).thenReturn(contextWithParticipants(1L, List.of(1L, 2L, 3L, 4L, 5L, 6L)));

        assertThrows(
            IllegalArgumentException.class,
            () -> service.add(1L, MatchingConstraint.Type.TOGETHER, List.of(1L, 2L, 3L, 4L, 5L, 6L), TEACHER_1)
        );
        verify(constraintRepository, never()).save(any());
    }

    @Test
    void rejectsDuplicateStudentIdsInSameConstraint() {
        when(contextService.findById(1L, TEACHER_1)).thenReturn(contextWithParticipants(1L, List.of(1L, 2L)));

        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class,
            () -> service.add(1L, MatchingConstraint.Type.TOGETHER, List.of(2L, 2L), TEACHER_1)
        );

        assertTrue(error.getMessage().contains("Student 2"));
        verify(constraintRepository, never()).save(any());
    }

    @Test
    void rejectsTransitiveTogetherAndApartContradiction() {
        when(contextService.findById(1L, TEACHER_1)).thenReturn(contextWithParticipants(1L, List.of(1L, 2L, 3L, 4L)));
        when(constraintRepository.findAllByContextIdOrderByIdAsc(1L)).thenReturn(List.of(
            persistedConstraint(1L, 1L, together(1L, 2L)),
            persistedConstraint(2L, 1L, together(2L, 3L))
        ));

        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class,
            () -> service.add(1L, MatchingConstraint.Type.APART, List.of(1L, 3L), TEACHER_1)
        );

        assertEquals("Students 1 and 3 must be both together and apart", error.getMessage());
        verify(constraintRepository, never()).save(any());
    }

    @Test
    void deletesConstraintBelongingToContext() {
        GroupingConstraint existing = persistedConstraint(5L, 1L, together(1L, 2L));
        when(contextService.findById(1L, TEACHER_1)).thenReturn(contextWithParticipants(1L, List.of(1L, 2L)));
        when(constraintRepository.findByIdAndContextId(5L, 1L)).thenReturn(Optional.of(existing));

        service.delete(1L, 5L, TEACHER_1);

        verify(constraintRepository).delete(existing);
    }

    @Test
    void deletingUnknownConstraintThrowsNotFound() {
        when(contextService.findById(1L, TEACHER_1)).thenReturn(contextWithParticipants(1L, List.of(1L, 2L)));
        when(constraintRepository.findByIdAndContextId(99L, 1L)).thenReturn(Optional.empty());

        assertThrows(GroupingConstraintNotFoundException.class, () -> service.delete(1L, 99L, TEACHER_1));
    }
}
