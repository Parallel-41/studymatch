package pt.upt.studymatch.imports.application;

import jakarta.validation.Validator;
import org.springframework.stereotype.Component;
import pt.upt.studymatch.academic.application.AcademicStructureService;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.imports.domain.ImportError;
import pt.upt.studymatch.imports.domain.ImportError.Code;
import pt.upt.studymatch.imports.domain.StudentCsv;
import pt.upt.studymatch.student.application.StudentService;
import pt.upt.studymatch.student.domain.Student;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Checks every row of an import file and collects all the errors; saves nothing (#179). */
@Component
public class StudentImportValidator {

    /** A spreadsheet runs a cell that starts with one of these (CSV injection). */
    private static final String FORMULA_STARTS = "=+-@\t\r";

    /** A line break or a tab inside quotes would otherwise reach the saved value. */
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");

    private static final DegreeProgram ANY_PROGRAMME = new DegreeProgram("-", "-");

    private final StudentService studentService;
    private final AcademicStructureService structureService;
    private final Validator validator;
    private final Clock clock;

    public StudentImportValidator(StudentService studentService, AcademicStructureService structureService,
                                  Validator validator, Clock clock) {
        this.studentService = studentService;
        this.structureService = structureService;
        this.validator = validator;
        this.clock = clock;
    }

    public ImportReport check(List<StudentCsv.Row> rows) {
        Check check = new Check();
        int valid = 0;
        for (StudentCsv.Row row : rows) {
            int errorsBefore = check.errors.size();
            check.row(row);
            valid += check.errors.size() == errorsBefore ? 1 : 0;
        }
        return new ImportReport(rows.size(), valid, List.copyOf(check.errors));
    }

    /** One file being checked: what the database and the lines before already have, and the errors so far. */
    private final class Check {

        private final Set<String> programmes = new HashSet<>();
        private final Taken numbers = new Taken(new HashSet<>(), new HashMap<>());
        private final Taken emails = new Taken(new HashSet<>(), new HashMap<>());
        private final List<ImportError> errors = new ArrayList<>();

        private Check() {
            structureService.programmes().forEach(programme -> programmes.add(programme.getCode()));
            studentService.findAll().forEach(student -> {
                numbers.saved().add(key(student.getNumber()));
                emails.saved().add(key(student.getEmail()));
            });
        }

        private void row(StudentCsv.Row row) {
            int columns = StudentCsv.COLUMNS.size();
            if (row.cells().size() != columns) {
                errors.add(new ImportError(row.line(), null, Code.COLUMNS,
                    "The line must have " + columns + " cells, got " + row.cells().size() + "."));
                return;
            }
            for (int i = 0; i < columns; i++) {
                cell(row.line(), StudentCsv.COLUMNS.get(i), row.cells().get(i));
            }
        }

        private void cell(int line, String field, String cell) {
            String value = cell.strip();
            if (value.isEmpty()) {
                add(line, field, Code.REQUIRED, field + " is required.");
            } else if (isFormula(cell) || isFormula(value)) {
                add(line, field, Code.FORMULA, field + " must not start with =, +, -, @, a tab or a carriage return.");
            } else if (CONTROL.matcher(value).find()) {
                add(line, field, Code.INVALID, field + " must not have line breaks, tabs or other control characters.");
            } else {
                value(line, field, value);
            }
        }

        private void value(int line, String field, String value) {
            if (field.equals("degreeProgramCode")) {
                if (!programmes.contains(value)) {
                    add(line, field, Code.UNKNOWN_PROGRAMME, "There is no programme " + value + ".");
                }
            } else if (!isValid(field, value)) {
                add(line, field, Code.INVALID, field + " is not valid.");
            } else if (field.equals("number")) {
                unique(line, field, value, numbers);
            } else if (field.equals("email")) {
                unique(line, field, value, emails);
            }
        }

        private void unique(int line, String field, String value, Taken taken) {
            Integer first = taken.lines().putIfAbsent(key(value), line);
            if (first != null) {
                add(line, field, Code.REPEATED, field + " is the same as on line " + first + ".");
            } else if (taken.saved().contains(key(value))) {
                add(line, field, Code.ALREADY_EXISTS, "A student with this " + field + " already exists.");
            }
        }

        private void add(int line, String field, Code code, String message) {
            errors.add(new ImportError(line, field, code, message));
        }
    }

    /** The values of a unique column: saved already, and on which line of the file. */
    private record Taken(Set<String> saved, Map<String, Integer> lines) {
    }

    /** MySQL compares numbers and e-mails without case. */
    private static String key(String value) {
        return value.toLowerCase(Locale.ROOT);
    }

    private static boolean isFormula(String cell) {
        return FORMULA_STARTS.indexOf(cell.charAt(0)) >= 0;
    }

    /** Asks {@link Student} itself: its constructor and the annotations that JPA checks when it saves. */
    private boolean isValid(String field, String value) {
        try {
            Object typed = field.equals("registrationYear") ? Integer.valueOf(value) : value;
            Student student = switch (field) {
                case "number" -> new Student(value, "-", "a@a.pt", 1900, ANY_PROGRAMME);
                case "name" -> new Student("-", value, "a@a.pt", 1900, ANY_PROGRAMME);
                case "email" -> new Student("-", "-", value, 1900, ANY_PROGRAMME);
                default -> new Student("-", "-", "a@a.pt", (Integer) typed, ANY_PROGRAMME);
            };
            student.validateFor(clock);
            return validator.validateValue(Student.class, field, typed).isEmpty();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
