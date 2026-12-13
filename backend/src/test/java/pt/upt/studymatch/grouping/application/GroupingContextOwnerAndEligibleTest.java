package pt.upt.studymatch.grouping.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.domain.Enrolment;
import pt.upt.studymatch.academic.domain.EnrolmentStatus;
import pt.upt.studymatch.academic.infrastructure.CourseUnitRepository;
import pt.upt.studymatch.academic.infrastructure.EnrolmentRepository;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.auth.infrastructure.UserAccountRepository;
import pt.upt.studymatch.common.domain.Confidence;
import pt.upt.studymatch.common.domain.Level;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.infrastructure.GroupingConstraintRepository;
import pt.upt.studymatch.grouping.infrastructure.GroupingContextRepository;
import pt.upt.studymatch.profile.application.ProfileService;
import pt.upt.studymatch.profile.domain.AreaLevel;
import pt.upt.studymatch.profile.domain.StudentProfile;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GroupingContextOwnerAndEligibleTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);
    private static final AuthenticatedUser TEACHER_1 =
        new AuthenticatedUser(2L, "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null);
    private static final AuthenticatedUser TEACHER_2 =
        new AuthenticatedUser(3L, "teacher2@upt.pt", "Demo Teacher 2", Role.TEACHER, null);
    private static final AuthenticatedUser STUDENT_USER =
        new AuthenticatedUser(10L, "s1@upt.pt", "Student 1", Role.STUDENT, 1L);

    @Mock private GroupingContextRepository contextRepository;
    @Mock private StudentRepository studentRepository;
    @Mock private GroupingConstraintRepository constraintRepository;
    @Mock private CourseUnitRepository courseUnitRepository;
    @Mock private EnrolmentRepository enrolmentRepository;
    @Mock private ProfileService profileService;
    @Mock private UserAccountRepository userAccountRepository;

    private GroupingContextService service;

    @BeforeEach
    void setUp() {
        service = new GroupingContextService(
            contextRepository,
            studentRepository,
            constraintRepository,
            courseUnitRepository,
            enrolmentRepository,
            profileService,
            userAccountRepository,
            CLOCK
        );
    }

    @Test
    void teacherListsOnlyOwnContextsAndCannotReadOrModifyAnotherTeachersContext() {
        GroupingContext owned = new GroupingContext("T1 Context", null, null, 2L, CLOCK);
        ReflectionTestUtils.setField(owned, "id", 100L);
        when(contextRepository.findAllByOwnerAccountIdOrderByIdDesc(2L)).thenReturn(List.of(owned));
        when(contextRepository.findWithStudentIdsById(100L)).thenReturn(Optional.of(owned));

        List<GroupingContext> visible = service.findAll(TEACHER_1);
        assertEquals(1, visible.size());
        verify(contextRepository).findAllByOwnerAccountIdOrderByIdDesc(2L);

        assertThrows(ContextAccessDeniedException.class, () -> service.findById(100L, TEACHER_2));
        assertThrows(ContextAccessDeniedException.class, () -> service.markReady(100L, TEACHER_2));
        assertThrows(ContextAccessDeniedException.class, () -> service.findAll(STUDENT_USER));
    }

    @Test
    void eligibleStudentsFiltersByCourseUnitMarksSelectedAndDetectsColdStart() {
        CourseUnit cu = mock(CourseUnit.class);
        when(cu.getId()).thenReturn(5L);

        GroupingContext context = new GroupingContext("QUAL Project", null, cu, 2L, CLOCK);
        ReflectionTestUtils.setField(context, "id", 50L);
        context.replaceParticipants(List.of(1L));

        Student s1 = mock(Student.class);
        when(s1.getId()).thenReturn(1L);
        when(s1.getNumber()).thenReturn("S001");
        when(s1.getName()).thenReturn("Ana");
        when(s1.getEmail()).thenReturn("ana@upt.pt");

        Student s2 = mock(Student.class);
        when(s2.getId()).thenReturn(2L);
        when(s2.getNumber()).thenReturn("S002");
        when(s2.getName()).thenReturn("Bruno");
        when(s2.getEmail()).thenReturn("bruno@upt.pt");

        when(contextRepository.findWithStudentIdsById(50L)).thenReturn(Optional.of(context));
        when(enrolmentRepository.findAllByCourseUnitId(5L)).thenReturn(List.of(
            new Enrolment(2L, cu, "2026/27", EnrolmentStatus.ENROLLED),
            new Enrolment(1L, cu, "2026/27", EnrolmentStatus.ENROLLED)
        ));
        when(studentRepository.findAllById(List.of(2L, 1L))).thenReturn(List.of(s2, s1));
        when(profileService.calculateFor(1L)).thenReturn(new StudentProfile(
            List.of(new AreaLevel("PROG", new Level(70.0), new Confidence(0.5))),
            List.of()
        ));
        when(profileService.calculateFor(2L)).thenReturn(new StudentProfile(
            List.of(new AreaLevel("PROG", new Level(60.0), new Confidence(0.0))),
            List.of()
        ));

        List<EligibleStudentView> eligible = service.findEligibleStudents(50L, TEACHER_1);

        assertEquals(2, eligible.size());
        assertEquals("S001", eligible.get(0).number());
        assertFalse(eligible.get(0).coldStart());
        assertTrue(eligible.get(0).selected());

        assertEquals("S002", eligible.get(1).number());
        assertTrue(eligible.get(1).coldStart());
        assertFalse(eligible.get(1).selected());
    }
}
