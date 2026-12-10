package pt.upt.studymatch.competency.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pt.upt.studymatch.competency.api.CompetencyAreaRequest;
import pt.upt.studymatch.competency.api.CompetencyRequest;
import pt.upt.studymatch.competency.domain.Competency;
import pt.upt.studymatch.competency.domain.CompetencyArea;
import pt.upt.studymatch.competency.infrastructure.CompetencyAreaRepository;
import pt.upt.studymatch.competency.infrastructure.CompetencyRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompetencyAdminServiceTest {

    private final CompetencyArea prog = new CompetencyArea("PROG", "Programming");
    private final CompetencyArea qual = new CompetencyArea("QUAL", "Software Quality");

    @Mock
    private CompetencyAreaRepository areaRepository;

    @Mock
    private CompetencyRepository competencyRepository;

    @InjectMocks
    private CompetencyAdminService service;

    @Test
    void renameAreaKeepsItsCode() {
        when(areaRepository.findById(1L)).thenReturn(Optional.of(prog));
        when(areaRepository.saveAndFlush(prog)).thenReturn(prog);

        service.renameArea(1L, new CompetencyAreaRequest(" Programação "));

        assertEquals("PROG", prog.getCode());
        assertEquals("Programação", prog.getName());
    }

    @Test
    void unknownAreaIsNotFound() {
        when(areaRepository.findById(9L)).thenReturn(Optional.empty());

        CatalogueEntryNotFoundException error = assertThrows(CatalogueEntryNotFoundException.class,
            () -> service.renameArea(9L, new CompetencyAreaRequest("X")));
        assertEquals("Competency area with id 9 not found", error.getMessage());
    }

    @Test
    void createPutsTheCompetencyInItsArea() {
        when(areaRepository.findByCode("PROG")).thenReturn(Optional.of(prog));
        when(competencyRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        Competency created = service.create(new CompetencyRequest(" PROG_FP ", "Functional Programming", " PROG "));

        assertEquals("PROG_FP", created.getCode());
        assertSame(prog, created.getArea());
    }

    @Test
    void unknownAreaCodeInTheBodyIsInvalidData() {
        when(areaRepository.findByCode("NOPE")).thenReturn(Optional.empty());

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
            () -> service.create(new CompetencyRequest("X", "Y", "NOPE")));
        assertEquals("Unknown competency area: NOPE", error.getMessage());
        verify(competencyRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateMovesACompetencyToAnotherArea() {
        Competency competency = new Competency("PROG_X", "Old", prog);
        when(competencyRepository.findById(3L)).thenReturn(Optional.of(competency));
        when(areaRepository.findByCode("QUAL")).thenReturn(Optional.of(qual));
        when(competencyRepository.saveAndFlush(competency)).thenReturn(competency);

        service.update(3L, new CompetencyRequest("QUAL_X", "New", "QUAL"));

        assertEquals("QUAL_X", competency.getCode());
        assertEquals("New", competency.getName());
        assertSame(qual, competency.getArea());
    }

    @Test
    void deleteRemovesAndFlushesSoAForeignKeyErrorIsSeenHere() {
        Competency competency = new Competency("PROG_X", "X", prog);
        when(competencyRepository.findById(3L)).thenReturn(Optional.of(competency));

        service.delete(3L);

        verify(competencyRepository).delete(competency);
        verify(competencyRepository).flush();
    }

    @Test
    void deletingAnUnknownCompetencyIsNotFound() {
        when(competencyRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(CatalogueEntryNotFoundException.class, () -> service.delete(9L));
    }
}
