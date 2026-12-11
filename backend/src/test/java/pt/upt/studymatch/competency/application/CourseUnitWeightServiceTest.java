package pt.upt.studymatch.competency.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.upt.studymatch.academic.application.CourseUnitNotFoundException;
import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.academic.infrastructure.CourseUnitRepository;
import pt.upt.studymatch.competency.api.UnitWeightRequest;
import pt.upt.studymatch.competency.api.UnitWeightRequest.Weight;
import pt.upt.studymatch.competency.api.UnitWeightResponse;
import pt.upt.studymatch.competency.domain.Competency;
import pt.upt.studymatch.competency.domain.CompetencyArea;
import pt.upt.studymatch.competency.domain.CourseUnitCompetency;
import pt.upt.studymatch.competency.infrastructure.CompetencyRepository;
import pt.upt.studymatch.competency.infrastructure.CourseUnitCompetencyRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseUnitWeightServiceTest {

    private static final CompetencyArea PROG = new CompetencyArea("PROG", "Programming");
    private static final Competency OO = competency(1L, "PROG_OO", "Object-Oriented Programming");
    private static final Competency ALG = competency(2L, "PROG_ALG", "Algorithms");

    @Mock
    private CourseUnitRepository courseUnitRepository;

    @Mock
    private CompetencyRepository competencyRepository;

    @Mock
    private CourseUnitCompetencyRepository weightRepository;

    @InjectMocks
    private CourseUnitWeightService service;

    private static Competency competency(long id, String code, String name) {
        Competency competency = new Competency(code, name, PROG);
        ReflectionTestUtils.setField(competency, "id", id);
        return competency;
    }

    private void unitProg1() {
        when(courseUnitRepository.findById(5L))
            .thenReturn(Optional.of(new CourseUnit("PROG1", "Programação I", 1, 1, 6, new DegreeProgram("LEI", "LEI"))));
    }

    private static UnitWeightRequest request(Weight... weights) {
        return new UnitWeightRequest(List.of(weights));
    }

    @Test
    void weightsAreShownInCatalogueOrder() {
        unitProg1();
        when(weightRepository.findByCourseUnitCodeIn(List.of("PROG1"))).thenReturn(List.of(
            new CourseUnitCompetency("PROG1", "PROG_ALG", 0.4), new CourseUnitCompetency("PROG1", "PROG_OO", 0.6)));
        when(competencyRepository.findAllByCodeIn(anyCollection())).thenReturn(List.of(ALG, OO));

        assertEquals(List.of(
            new UnitWeightResponse("PROG_OO", "Object-Oriented Programming", "PROG", 0.6),
            new UnitWeightResponse("PROG_ALG", "Algorithms", "PROG", 0.4)), service.weightsOf(5L));
    }

    @Test
    void replaceDeletesTheOldWeightsAndSavesTheNewOnes() {
        unitProg1();
        when(competencyRepository.findAllByCodeIn(anyCollection())).thenReturn(List.of(OO));

        service.replace(5L, request(new Weight(" PROG_OO ", 1.0)));

        verify(weightRepository).deleteByCourseUnitCode("PROG1");
        verify(weightRepository).saveAll(org.mockito.ArgumentMatchers.argThat(saved -> {
            CourseUnitCompetency only = ((List<CourseUnitCompetency>) saved).get(0);
            return ((List<?>) saved).size() == 1 && only.getCompetencyCode().equals("PROG_OO") && only.getWeight() == 1.0;
        }));
    }

    @Test
    void anEmptyListRemovesEveryWeight() {
        unitProg1();

        assertEquals(List.of(), service.replace(5L, request()));
        verify(weightRepository).deleteByCourseUnitCode("PROG1");
    }

    @Test
    void weightsOutsideZeroToOneAreRefused() {
        unitProg1();

        // Boundaries of ]0, 1]: 0 and 1.01 out, 1 in (previous test).
        assertThrows(IllegalArgumentException.class, () -> service.replace(5L, request(new Weight("PROG_OO", 0.0))));
        assertThrows(IllegalArgumentException.class, () -> service.replace(5L, request(new Weight("PROG_OO", 1.01))));
        verify(weightRepository, never()).deleteByCourseUnitCode(anyString());
    }

    @Test
    void aCompetencyTwiceIsRefused() {
        unitProg1();

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
            () -> service.replace(5L, request(new Weight("PROG_OO", 0.5), new Weight("PROG_OO ", 0.5))));
        assertEquals("Competency PROG_OO appears more than once", error.getMessage());
    }

    @Test
    void unknownCompetenciesAreNamedAndNothingChanges() {
        unitProg1();
        when(competencyRepository.findAllByCodeIn(anyCollection())).thenReturn(List.of(OO));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
            () -> service.replace(5L, request(new Weight("PROG_OO", 0.5), new Weight("NOPE", 0.5))));
        assertEquals("Unknown competencies: [NOPE]", error.getMessage());
        verify(weightRepository, never()).saveAll(any());
    }

    @Test
    void unknownCourseUnitIsNotFound() {
        when(courseUnitRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(CourseUnitNotFoundException.class, () -> service.weightsOf(9L));
    }
}
