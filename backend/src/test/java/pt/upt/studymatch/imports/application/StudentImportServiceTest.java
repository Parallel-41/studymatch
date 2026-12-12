package pt.upt.studymatch.imports.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.imports.application.StudentImportService.ImportOutcome;
import pt.upt.studymatch.imports.application.StudentImportService.ImportedCredential;
import pt.upt.studymatch.imports.domain.ImportError;
import pt.upt.studymatch.imports.domain.ImportFileException;
import pt.upt.studymatch.student.application.StudentCommand;
import pt.upt.studymatch.student.application.StudentService;
import pt.upt.studymatch.student.application.StudentService.CreatedStudent;
import pt.upt.studymatch.student.domain.Student;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentImportServiceTest {
    private static final byte[] FILE = "number,name,email,registrationYear,degreeProgramCode\na1,Ana Reis,ana@upt.pt,2024,LEI\na2,Rui,rui@upt.pt,2025,LEI\n".getBytes(StandardCharsets.UTF_8);
    private static final ImportReport GOOD = new ImportReport(2, 2, List.of());
    private static final ImportReport BAD = new ImportReport(2, 1, List.of(new ImportError(3, "email", ImportError.Code.INVALID, "email is not valid.")));
    private static final DegreeProgram LEI = new DegreeProgram("LEI", "LEI");

    @Mock private StudentImportValidator validator;
    @Mock private StudentService students;
    private StudentImportService service;

    @BeforeEach void setUp() { service = new StudentImportService(validator, students); }

    @Test void thePreviewReportsAndSavesNothing() {
        when(validator.check(anyList())).thenReturn(GOOD);
        assertEquals(GOOD, service.preview(FILE));
        verifyNoInteractions(students);
    }

    @Test void theImportCreatesEveryStudentWithInitialPasswords() {
        StudentCommand c1 = new StudentCommand("a1", "Ana Reis", "ana@upt.pt", 2024, "LEI");
        StudentCommand c2 = new StudentCommand("a2", "Rui", "rui@upt.pt", 2025, "LEI");
        when(validator.check(anyList())).thenReturn(GOOD);
        when(students.createWithInitialPassword(c1)).thenReturn(new CreatedStudent(new Student("a1", "Ana Reis", "ana@upt.pt", 2024, LEI), "P1#2026"));
        when(students.createWithInitialPassword(c2)).thenReturn(new CreatedStudent(new Student("a2", "Rui", "rui@upt.pt", 2025, LEI), "P2#2026"));
        ImportOutcome out = service.importStudentsWithPasswords(FILE);
        assertEquals(List.of(new ImportedCredential("a1", "ana@upt.pt", "P1#2026"), new ImportedCredential("a2", "rui@upt.pt", "P2#2026")), out.credentials());
        InOrder o = inOrder(students);
        o.verify(students).createWithInitialPassword(c1);
        o.verify(students).createWithInitialPassword(c2);
        o.verifyNoMoreInteractions();
    }

    @Test void oneErrorStopsTheWholeImport() {
        when(validator.check(anyList())).thenReturn(BAD);
        assertEquals(List.of(), service.importStudentsWithPasswords(FILE).credentials());
        verifyNoInteractions(students);
    }

    @Test void aFileThatCannotBeReadIsNotChecked() {
        assertThrows(ImportFileException.class, () -> service.importStudentsWithPasswords(new byte[0]));
        verifyNoInteractions(validator, students);
    }
}
