package pt.upt.studymatch.imports.application;

import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pt.upt.studymatch.academic.application.AcademicStructureService;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.imports.domain.ImportError;
import pt.upt.studymatch.imports.domain.ImportError.Code;
import pt.upt.studymatch.imports.domain.StudentCsv;
import pt.upt.studymatch.student.application.StudentService;
import pt.upt.studymatch.student.domain.Student;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentImportValidatorTest {

    private static final DegreeProgram LEI = new DegreeProgram("LEI", "Informática");

    @Mock
    private StudentService students;

    @Mock
    private AcademicStructureService structure;

    private StudentImportValidator validator;

    @BeforeEach
    void setUp() {
        Clock december2026 = Clock.fixed(Instant.parse("2026-12-11T09:00:00Z"), ZoneOffset.UTC);
        lenient().when(structure.programmes()).thenReturn(List.of(LEI));
        validator = new StudentImportValidator(students, structure,
            Validation.buildDefaultValidatorFactory().getValidator(), december2026);
    }

    private static StudentCsv.Row row(int line, String... cells) {
        return new StudentCsv.Row(line, List.of(cells));
    }

    private static StudentCsv.Row ana(int line) {
        return row(line, "a1", "Ana Reis", "ana@upt.pt", "2024", "LEI");
    }

    /** The row of Ana with one cell changed. */
    private static StudentCsv.Row with(String field, String value) {
        List<String> cells = new ArrayList<>(ana(2).cells());
        cells.set(StudentCsv.COLUMNS.indexOf(field), value);
        return new StudentCsv.Row(2, cells);
    }

    private List<ImportError> errorsOf(StudentCsv.Row... rows) {
        return validator.check(List.of(rows)).errors();
    }

    private void assertOnlyError(String field, Code code, StudentCsv.Row... rows) {
        List<ImportError> errors = errorsOf(rows);
        assertEquals(1, errors.size(), errors::toString);
        assertEquals(field, errors.getFirst().field());
        assertEquals(code, errors.getFirst().code());
        assertEquals(rows[rows.length - 1].line(), errors.getFirst().line());
    }

    @Test
    void aGoodFileHasNoErrors() {
        ImportReport report = validator.check(List.of(ana(2), row(3, "a2", "Rui", "rui@upt.pt", "2025", "LEI")));

        assertEquals(new ImportReport(2, 2, List.of()), report);
    }

    @Test
    void spacesAroundACellDoNotCount() {
        assertEquals(List.of(), errorsOf(row(2, " a1 ", " Ana ", " ana@upt.pt ", " 2024 ", " LEI ")));
    }

    @Test
    void aRowWithSeveralErrorsListsAllAndCountsAsOneInvalidRow() {
        ImportReport report = validator.check(List.of(ana(2), row(3, "", "Rui", "rui", "2050", "XXX")));

        assertEquals(2, report.rows());
        assertEquals(1, report.valid());
        assertEquals(List.of("number", "email", "registrationYear", "degreeProgramCode"),
            report.errors().stream().map(ImportError::field).toList());
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 6})
    void aRowNeedsFiveCells(int cells) {
        assertOnlyError(null, Code.COLUMNS, new StudentCsv.Row(2, Collections.nCopies(cells, "x")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"number", "name", "email", "registrationYear", "degreeProgramCode"})
    void everyCellIsRequired(String field) {
        assertOnlyError(field, Code.REQUIRED, with(field, "  "));
    }

    @ParameterizedTest(name = "{0}: {1} characters -> {2}")
    @CsvSource({"number, 50, true", "number, 51, false", "name, 255, true", "name, 256, false"})
    void numberAndNameHaveTheLimitsOfAStudent(String field, int length, boolean valid) {
        if (valid) {
            assertEquals(List.of(), errorsOf(with(field, "x".repeat(length))));
        } else {
            assertOnlyError(field, Code.INVALID, with(field, "x".repeat(length)));
        }
    }

    /** The last one passes the rule of Student but not the @Email that JPA checks when it saves. */
    @ParameterizedTest
    @ValueSource(strings = {"ana", "ana@", "ana@.pt", "ana@upt", "a na@upt.pt", "a@b@upt.pt", "ana..reis@upt.pt"})
    void theEmailMustBeValid(String email) {
        assertOnlyError("email", Code.INVALID, with("email", email));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"1899, false", "1900, true", "2026, true", "2027, false", "20.4, false", "abc, false",
        "99999999999, false"})
    void theYearIsFrom1900ToTheCurrentAcademicYear(String year, boolean valid) {
        if (valid) {
            assertEquals(List.of(), errorsOf(with("registrationYear", year)));
        } else {
            assertOnlyError("registrationYear", Code.INVALID, with("registrationYear", year));
        }
    }

    @Test
    void theProgrammeMustExist() {
        assertOnlyError("degreeProgramCode", Code.UNKNOWN_PROGRAMME, with("degreeProgramCode", "MEI"));
    }

    @Test
    void aNumberMayAppearOnlyOnceInTheFile() {
        assertOnlyError("number", Code.REPEATED, ana(2), row(5, "A1", "Rui", "rui@upt.pt", "2024", "LEI"));
    }

    @Test
    void anEmailMayAppearOnlyOnceInTheFile() {
        assertOnlyError("email", Code.REPEATED, ana(2), row(5, "a2", "Rui", "ANA@upt.pt", "2024", "LEI"));
    }

    @Test
    void theNumberMustNotBelongToAStudentAlready() {
        when(students.findAll()).thenReturn(List.of(new Student("A1", "Old", "old@upt.pt", 2020, LEI)));

        assertOnlyError("number", Code.ALREADY_EXISTS, ana(2));
    }

    @Test
    void theEmailMustNotBelongToAStudentAlready() {
        when(students.findAll()).thenReturn(List.of(new Student("a0", "Old", "ANA@upt.pt", 2020, LEI)));

        assertOnlyError("email", Code.ALREADY_EXISTS, ana(2));
    }

    /** CSV injection: a spreadsheet that opens the data later would run these cells as formulas. */
    @ParameterizedTest
    @ValueSource(strings = {"=1+1", "+351", "-1", "@SUM(A1)", "\tx", "\rx", "  =1+1"})
    void aCellThatASpreadsheetWouldRunIsRefused(String cell) {
        assertOnlyError("name", Code.FORMULA, with("name", cell));
    }

    @ParameterizedTest
    @ValueSource(strings = {"number", "name", "email", "registrationYear", "degreeProgramCode"})
    void formulasAreRefusedInEveryColumn(String field) {
        assertOnlyError(field, Code.FORMULA, with(field, "=1+1"));
    }

    /** A quoted cell can hold them, but they must not be saved in a student. */
    @ParameterizedTest
    @ValueSource(strings = {"Ana\nMaria", "Ana\r\nMaria", "Ana\rMaria", "Ana\tMaria", "Ana\u0000Maria"})
    void controlCharactersInsideACellAreRefused(String name) {
        assertOnlyError("name", Code.INVALID, with("name", name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ana-Maria", "Ana = Reis", "A+B", "D'Orey"})
    void theSameSignsAreFineInsideACell(String name) {
        assertEquals(List.of(), errorsOf(with("name", name)));
    }
}
