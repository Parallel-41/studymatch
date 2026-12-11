package pt.upt.studymatch.imports.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pt.upt.studymatch.imports.domain.ImportError;
import pt.upt.studymatch.imports.domain.ImportFileException;
import pt.upt.studymatch.student.application.StudentCommand;
import pt.upt.studymatch.student.application.StudentService;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentImportServiceTest {

    private static final byte[] FILE = """
        number,name,email,registrationYear,degreeProgramCode
        a1, Ana Reis ,ana@upt.pt,2024,LEI
        a2,Rui,rui@upt.pt, 2025 ,LEI
        """.getBytes(StandardCharsets.UTF_8);

    private static final ImportReport GOOD = new ImportReport(2, 2, List.of());
    private static final ImportReport BAD = new ImportReport(2, 1, List.of(
        new ImportError(3, "email", ImportError.Code.INVALID, "email is not valid.")));

    @Mock
    private StudentImportValidator validator;

    @Mock
    private StudentService students;

    private StudentImportService service;

    @BeforeEach
    void setUp() {
        service = new StudentImportService(validator, students);
    }

    @Test
    void thePreviewReportsAndSavesNothing() {
        when(validator.check(anyList())).thenReturn(GOOD);

        assertEquals(GOOD, service.preview(FILE));
        verifyNoInteractions(students);
    }

    @Test
    void theImportCreatesEveryStudentInTheOrderOfTheFile() {
        when(validator.check(anyList())).thenReturn(GOOD);

        assertEquals(GOOD, service.importStudents(FILE));

        InOrder order = inOrder(students);
        order.verify(students).create(new StudentCommand("a1", "Ana Reis", "ana@upt.pt", 2024, "LEI"));
        order.verify(students).create(new StudentCommand("a2", "Rui", "rui@upt.pt", 2025, "LEI"));
        order.verifyNoMoreInteractions();
    }

    @Test
    void oneErrorStopsTheWholeImport() {
        when(validator.check(anyList())).thenReturn(BAD);

        assertEquals(BAD, service.importStudents(FILE));
        verifyNoInteractions(students);
    }

    @Test
    void aFileThatCannotBeReadIsNotChecked() {
        assertThrows(ImportFileException.class, () -> service.importStudents(new byte[0]));
        verifyNoInteractions(validator, students);
    }
}
