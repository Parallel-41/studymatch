package pt.upt.studymatch.imports.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.imports.domain.StudentCsv;
import pt.upt.studymatch.student.application.StudentCommand;
import pt.upt.studymatch.student.application.StudentService;
import pt.upt.studymatch.student.application.StudentService.CreatedStudent;
import java.util.ArrayList;
import java.util.List;

@Service
public class StudentImportService {
    private final StudentImportValidator validator;
    private final StudentService studentService;

    public StudentImportService(StudentImportValidator validator, StudentService studentService) {
        this.validator = validator;
        this.studentService = studentService;
    }

    public record ImportedCredential(String number, String email, String initialPassword) {}
    public record ImportOutcome(ImportReport report, List<ImportedCredential> credentials) {}

    @Transactional(readOnly = true)
    public ImportReport preview(byte[] file) { return validator.check(StudentCsv.read(file)); }

    @Transactional
    public ImportReport importStudents(byte[] file) { return importStudentsWithPasswords(file).report(); }

    @Transactional
    public ImportOutcome importStudentsWithPasswords(byte[] file) {
        List<StudentCsv.Row> rows = StudentCsv.read(file);
        ImportReport report = validator.check(rows);
        if (report.hasErrors()) return new ImportOutcome(report, List.of());
        List<ImportedCredential> credentials = new ArrayList<>(rows.size());
        for (StudentCsv.Row row : rows) {
            CreatedStudent created = studentService.createWithInitialPassword(command(row.cells()));
            credentials.add(new ImportedCredential(created.student().getNumber(), created.student().getEmail(), created.initialPassword()));
        }
        return new ImportOutcome(report, List.copyOf(credentials));
    }

    private static StudentCommand command(List<String> cells) {
        List<String> v = cells.stream().map(String::strip).toList();
        return new StudentCommand(v.get(0), v.get(1), v.get(2), Integer.valueOf(v.get(3)), v.get(4));
    }
}
