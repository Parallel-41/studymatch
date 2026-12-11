package pt.upt.studymatch.imports.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.imports.domain.StudentCsv;
import pt.upt.studymatch.student.application.StudentCommand;
import pt.upt.studymatch.student.application.StudentService;

import java.util.List;

/** Imports the students of a CSV file: all of them or none (#179). */
@Service
public class StudentImportService {

    private final StudentImportValidator validator;
    private final StudentService studentService;

    public StudentImportService(StudentImportValidator validator, StudentService studentService) {
        this.validator = validator;
        this.studentService = studentService;
    }

    /** Reports what the file would import; saves nothing. */
    @Transactional(readOnly = true)
    public ImportReport preview(byte[] file) {
        return validator.check(StudentCsv.read(file));
    }

    /** Creates every student of the file, unless the report has errors. */
    @Transactional
    public ImportReport importStudents(byte[] file) {
        List<StudentCsv.Row> rows = StudentCsv.read(file);
        ImportReport report = validator.check(rows);
        if (!report.hasErrors()) {
            rows.forEach(row -> studentService.create(command(row.cells())));
        }
        return report;
    }

    /** The cells of a checked row, in the order of {@link StudentCsv#COLUMNS}. */
    private static StudentCommand command(List<String> cells) {
        List<String> values = cells.stream().map(String::strip).toList();
        return new StudentCommand(values.get(0), values.get(1), values.get(2), Integer.valueOf(values.get(3)),
            values.get(4));
    }
}
