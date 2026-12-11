package pt.upt.studymatch.grouping.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.competency.domain.CompetencyArea;
import pt.upt.studymatch.competency.infrastructure.CompetencyAreaRepository;
import pt.upt.studymatch.grouping.domain.GroupGeneration;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;
import pt.upt.studymatch.grouping.domain.MatchingConstraint;
import pt.upt.studymatch.grouping.domain.UnsatisfiableConstraintsException;
import pt.upt.studymatch.grouping.infrastructure.GroupingConstraintRepository;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.domain.NotEnoughStudentsException;
import pt.upt.studymatch.grouping.infrastructure.GroupGenerationRepository;
import pt.upt.studymatch.profile.application.ProfileService;
import pt.upt.studymatch.common.domain.Confidence;
import pt.upt.studymatch.common.domain.Level;
import pt.upt.studymatch.profile.domain.AreaLevel;
import pt.upt.studymatch.profile.domain.StudentProfile;
import pt.upt.studymatch.student.domain.Student;
import pt.upt.studymatch.student.infrastructure.StudentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GroupGenerationServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T10:00:00Z"), ZoneOffset.UTC);
    private static final AuthenticatedUser TEACHER_1 =
        new AuthenticatedUser(2L, "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null);
    private static final List<String> AREAS = List.of("PROG", "DB", "WEB", "QUAL", "MATH", "SOFT");

    @Mock
    private GroupingContextService contextService;
    @Mock
    private StudentRepository studentRepository;
    @Mock
    private ProfileService profileService;
    @Mock
    private CompetencyAreaRepository areaRepository;
    @Mock
    private GroupGenerationRepository generationRepository;
    @Mock
    private GroupingConstraintRepository constraintRepository;

    private GroupGenerationService service;

    @BeforeEach
    void setUp() {
        service = new GroupGenerationService(contextService, studentRepository, profileService, areaRepository,
            generationRepository, constraintRepository, CLOCK);
        when(areaRepository.findAllByOrderByIdAsc()).thenReturn(AREAS.stream()
            .map(code -> new CompetencyArea(code, "Area " + code)).toList());
        when(generationRepository.save(any(GroupGeneration.class))).thenAnswer(call -> call.getArgument(0));
        when(profileService.calculateFor(anyLong())).thenAnswer(call -> profile(call.getArgument(0)));
    }

    /** Different levels per student; even ids have no data in DB (R9). */
    private static StudentProfile profile(long id) {
        List<AreaLevel> areas = new ArrayList<>();
        for (int a = 0; a < AREAS.size(); a++) {
            boolean noData = a == 1 && id % 2 == 0;
            areas.add(noData ? AreaLevel.noData(AREAS.get(a))
                : new AreaLevel(AREAS.get(a), new Level((id * 17 + a * 29) % 101), new Confidence(0.8)));
        }
        return new StudentProfile(areas, List.of());
    }

    private void contextWith(int students) {
        GroupingContext context = new GroupingContext("Project teams", null, null, 2L, CLOCK);
        List<Long> ids = LongStream.rangeClosed(1, students).boxed().toList();
        context.replaceParticipants(ids);
        when(contextService.findById(7L, TEACHER_1)).thenReturn(context);
        List<Student> found = ids.stream().map(this::student).toList();
        when(studentRepository.findAllById(ids)).thenReturn(found);
    }

    private Student student(long id) {
        Student student = mock(Student.class);
        when(student.getId()).thenReturn(id);
        when(student.getNumber()).thenReturn("ST-" + id);
        when(student.getName()).thenReturn("Student " + id);
        return student;
    }

    @Test
    void generates23StudentsAs5Plus5Plus5Plus4Plus4AndKeepsEveryStudentOnce() {
        contextWith(23);

        GroupGenerationView generation = service.generate(7L, 42L, TEACHER_1);

        assertEquals(List.of(5, 5, 5, 4, 4), generation.groups().stream().map(g -> g.members().size()).toList());
        List<Long> placed = generation.groups().stream()
            .flatMap(g -> g.members().stream()).map(GroupGenerationView.MemberView::studentId).sorted().toList();
        assertEquals(LongStream.rangeClosed(1, 23).boxed().toList(), placed);
        assertEquals(42L, generation.seed());
        assertEquals(Instant.parse("2026-11-29T10:00:00Z"), generation.generatedAt());
        assertNull(generation.warning());
    }

    @Test
    void sameStudentsAndSeedGiveTheSameGroups() {
        contextWith(13);

        GroupGenerationView first = service.generate(7L, 2026L, TEACHER_1);
        GroupGenerationView second = service.generate(7L, 2026L, TEACHER_1);

        assertEquals(memberIds(first), memberIds(second));
        assertEquals(first.score(), second.score());
    }

    @Test
    void storesASnapshotWithNamesNullLevelsAndExplanations() {
        contextWith(8);

        GroupGenerationView generation = service.generate(7L, 1L, TEACHER_1);

        GroupGenerationView.MemberView evenMember = generation.groups().stream()
            .flatMap(g -> g.members().stream()).filter(m -> m.studentId() == 2L).findFirst().orElseThrow();
        assertEquals("ST-2", evenMember.number());
        assertEquals("Student 2", evenMember.name());
        assertNull(evenMember.areas().get(1).level(), "no data stays null, never 0 (R9)");
        assertEquals(0.8, evenMember.areas().get(0).confidence());
        generation.groups().forEach(group -> {
            assertEquals(6, group.areas().size());
            assertEquals("Area PROG", group.areas().get(0).name());
            assertTrue(group.explanation().startsWith("Covers"));
            group.members().forEach(m -> assertTrue(!m.explanation().isBlank()));
        });
    }

    @Test
    void scoresAreRoundedToOneDecimal() {
        contextWith(10);

        GroupGenerationView generation = service.generate(7L, 3L, TEACHER_1);

        assertEquals(generation.score(), Math.round(generation.score() * 10) / 10.0);
        generation.groups().forEach(g -> assertEquals(g.score(), Math.round(g.score() * 10) / 10.0));
    }

    @Test
    void impossibleSplitIsGeneratedWithItsWarning() {
        contextWith(7);

        GroupGenerationView generation = service.generate(7L, 1L, TEACHER_1);

        assertEquals(List.of(4, 3), generation.groups().stream().map(g -> g.members().size()).toList());
        assertTrue(generation.warning() != null && !generation.warning().isBlank());
    }

    @Test
    void fewerThanFourStudentsIsRejectedAndNothingIsSaved() {
        contextWith(3);

        assertThrows(NotEnoughStudentsException.class, () -> service.generate(7L, 1L, TEACHER_1));
        verify(generationRepository, never()).save(any());
    }

    @Test
    void withoutSeedARandomSeedBelow2Pow31IsStored() {
        contextWith(5);

        GroupGenerationView generation = service.generate(7L, null, TEACHER_1);

        assertTrue(generation.seed() >= 0 && generation.seed() < Integer.MAX_VALUE);
    }

    @Test
    void historyOfUnknownContextGivesNotFound() {
        when(contextService.findById(99L, TEACHER_1)).thenThrow(new GroupingContextNotFoundException(99L));

        assertThrows(GroupingContextNotFoundException.class, () -> service.history(99L, TEACHER_1));
    }

    @Test
    void generationOfAnotherContextGivesNotFound() {
        when(generationRepository.findByIdAndContextId(5L, 7L)).thenReturn(Optional.empty());

        assertThrows(GroupGenerationNotFoundException.class, () -> service.find(7L, 5L, TEACHER_1));
    }

    private void constraints(MatchingConstraint... constraints) {
        when(constraintRepository.findAllByContextIdOrderByIdAsc(7L)).thenReturn(List.of(constraints).stream()
            .map(c -> new GroupingConstraint(7L, c)).toList());
    }

    private static int groupOf(GroupGenerationView generation, long studentId) {
        return generation.groups().stream()
            .filter(g -> g.members().stream().anyMatch(m -> m.studentId() == studentId))
            .findFirst().orElseThrow().number();
    }

    @Test
    void teacherConstraintsAreRespectedAndExplained() {
        contextWith(10);
        constraints(MatchingConstraint.together(1L, 2L), MatchingConstraint.apart(3L, 4L));

        GroupGenerationView generation = service.generate(7L, 42L, TEACHER_1);

        assertEquals(groupOf(generation, 1L), groupOf(generation, 2L));
        assertTrue(groupOf(generation, 3L) != groupOf(generation, 4L));
        GroupGenerationView.MemberView placed = generation.groups().stream().flatMap(g -> g.members().stream())
            .filter(m -> m.studentId() == 1L).findFirst().orElseThrow();
        assertTrue(placed.explanation().contains("Placed by the teacher's constraint."));
    }

    @Test
    void constraintWithAStudentWhoLeftIsRejectedAndNothingIsSaved() {
        contextWith(8);
        constraints(MatchingConstraint.together(1L, 99L));

        UnsatisfiableConstraintsException error =
            assertThrows(UnsatisfiableConstraintsException.class, () -> service.generate(7L, 1L, TEACHER_1));
        assertTrue(error.getMessage().contains("Student 99"));
        verify(generationRepository, never()).save(any());
    }

    @Test
    void memberLevelsAndConfidenceAreRoundedLikeTheProfile() {
        contextWith(4);
        when(profileService.calculateFor(anyLong())).thenReturn(new StudentProfile(
            List.of(new AreaLevel("PROG", new Level(72.345), new Confidence(0.6789))), List.of()));

        GroupGenerationView generation = service.generate(7L, 1L, TEACHER_1);

        GroupGenerationView.MemberAreaView area = generation.groups().get(0).members().get(0).areas().get(0);
        assertEquals(72.3, area.level());
        assertEquals(0.68, area.confidence());
    }

    private static List<List<Long>> memberIds(GroupGenerationView generation) {
        return generation.groups().stream()
            .map(g -> g.members().stream().map(GroupGenerationView.MemberView::studentId).toList())
            .toList();
    }
}
