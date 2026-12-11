package pt.upt.studymatch.academic.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.academic.api.CourseUnitRequest;
import pt.upt.studymatch.academic.api.ProgrammeRequest;
import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.academic.domain.Teacher;
import pt.upt.studymatch.academic.infrastructure.CourseUnitRepository;
import pt.upt.studymatch.academic.infrastructure.DegreeProgramRepository;
import pt.upt.studymatch.academic.infrastructure.TeacherRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AcademicStructureServiceTest {

    @Mock
    private DegreeProgramRepository programmeRepository;

    @Mock
    private CourseUnitRepository courseUnitRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @InjectMocks
    private AcademicStructureService service;

    private static <T> T withId(T entity, long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    private static CourseUnitRequest unitRequest(Long programmeId, List<Long> teacherIds) {
        return new CourseUnitRequest(" ES1 ", " Engenharia de Software I ", 2, 2, 6, programmeId, teacherIds);
    }

    @Test
    void programmesAreSortedByCode() {
        DegreeProgram lei = new DegreeProgram("LEI", "Informática");
        DegreeProgram gest = new DegreeProgram("GEST", "Gestão");
        when(programmeRepository.findAll()).thenReturn(List.of(lei, gest));

        assertEquals(List.of(gest, lei), service.programmes());
    }

    @Test
    void createProgrammeTrimsCodeAndName() {
        when(programmeRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        DegreeProgram created = service.createProgramme(new ProgrammeRequest(" LEGI ", " Gestão Industrial "));

        assertEquals("LEGI", created.getCode());
        assertEquals("Gestão Industrial", created.getName());
    }

    @Test
    void updatingAnUnknownProgrammeIsNotFound() {
        when(programmeRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(ProgrammeNotFoundException.class,
            () -> service.updateProgramme(9L, new ProgrammeRequest("X", "Y")));
    }

    @Test
    void createCourseUnitLinksProgrammeAndTeachers() {
        DegreeProgram lei = withId(new DegreeProgram("LEI", "Informática"), 1L);
        Teacher t1 = withId(new Teacher("Ana", "ana@upt.pt"), 1L);
        Teacher t2 = withId(new Teacher("Rui", "rui@upt.pt"), 2L);
        when(programmeRepository.findById(1L)).thenReturn(Optional.of(lei));
        when(teacherRepository.findAllById(Set.of(1L, 2L))).thenReturn(List.of(t2, t1));
        when(courseUnitRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        CourseUnit created = service.createCourseUnit(unitRequest(1L, List.of(2L, 1L, 2L)));

        assertEquals("ES1", created.getCode());
        assertEquals("Engenharia de Software I", created.getName());
        assertSame(lei, created.getDegreeProgram());
        assertEquals(List.of(t1, t2), created.getTeachers(), "teachers by id, duplicates once");
    }

    @Test
    void createCourseUnitWithoutTeachers() {
        when(programmeRepository.findById(1L)).thenReturn(Optional.of(new DegreeProgram("LEI", "Informática")));
        when(courseUnitRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        assertTrue(service.createCourseUnit(unitRequest(1L, null)).getTeachers().isEmpty());
    }

    @Test
    void unknownProgrammeInTheBodyIsInvalidData() {
        when(programmeRepository.findById(7L)).thenReturn(Optional.empty());

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
            () -> service.createCourseUnit(unitRequest(7L, List.of())));
        assertEquals("Unknown programme: 7", error.getMessage());
        verify(courseUnitRepository, never()).saveAndFlush(any());
    }

    @Test
    void unknownTeachersAreNamed() {
        when(programmeRepository.findById(1L)).thenReturn(Optional.of(new DegreeProgram("LEI", "Informática")));
        when(teacherRepository.findAllById(Set.of(1L, 5L, 6L)))
            .thenReturn(List.of(withId(new Teacher("Ana", "ana@upt.pt"), 1L)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
            () -> service.createCourseUnit(unitRequest(1L, List.of(6L, 1L, 5L))));
        assertEquals("Unknown teachers: [5, 6]", error.getMessage());
    }

    @Test
    void updateCourseUnitReplacesEveryField() {
        DegreeProgram lei = new DegreeProgram("LEI", "Informática");
        DegreeProgram legi = new DegreeProgram("LEGI", "Gestão Industrial");
        Teacher ana = withId(new Teacher("Ana", "ana@upt.pt"), 1L);
        CourseUnit unit = new CourseUnit("OLD", "Old name", 1, 1, 3, lei);
        unit.assignTeachers(Set.of(ana));
        when(courseUnitRepository.findById(4L)).thenReturn(Optional.of(unit));
        when(programmeRepository.findById(2L)).thenReturn(Optional.of(legi));
        when(courseUnitRepository.saveAndFlush(unit)).thenReturn(unit);

        service.updateCourseUnit(4L, unitRequest(2L, List.of()));

        assertEquals("ES1", unit.getCode());
        assertEquals(2, unit.getCurricularYear());
        assertEquals(2, unit.getSemester());
        assertEquals(6, unit.getEcts());
        assertSame(legi, unit.getDegreeProgram());
        assertTrue(unit.getTeachers().isEmpty());
    }

    @Test
    void updatingAnUnknownCourseUnitIsNotFound() {
        when(courseUnitRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(CourseUnitNotFoundException.class, () -> service.updateCourseUnit(9L, unitRequest(1L, null)));
    }
}
