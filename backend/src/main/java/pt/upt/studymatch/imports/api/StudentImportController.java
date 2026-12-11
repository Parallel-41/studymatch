package pt.upt.studymatch.imports.api;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pt.upt.studymatch.imports.api.ImportResult.InitialPassword;
import pt.upt.studymatch.imports.application.ImportReport;
import pt.upt.studymatch.imports.application.StudentImportService;
import pt.upt.studymatch.imports.application.StudentImportService.ImportOutcome;
import pt.upt.studymatch.imports.domain.ImportFileException;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping(path = "/api/imports/students", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
public class StudentImportController {
    private final StudentImportService importService;
    private final Clock clock;

    public StudentImportController(StudentImportService importService, Clock clock) {
        this.importService = importService;
        this.clock = clock;
    }

    @PostMapping("/preview")
    public ImportReport preview(@RequestParam("file") MultipartFile file) throws IOException {
        return importService.preview(file.getBytes());
    }

    @PostMapping
    public ResponseEntity<Object> importStudents(@RequestParam("file") MultipartFile file, HttpServletRequest request) throws IOException {
        ImportOutcome outcome = importService.importStudentsWithPasswords(file.getBytes());
        ImportReport report = outcome.report();
        if (report.hasErrors()) return badRequest("The file has errors, so no student was imported.", report, request);
        List<InitialPassword> passwords = outcome.credentials().stream()
            .map(c -> new InitialPassword(c.number(), c.email(), c.initialPassword())).toList();
        return ResponseEntity.status(HttpStatus.CREATED).body(new ImportResult(report.valid(), passwords));
    }

    @ExceptionHandler(ImportFileException.class)
    public ResponseEntity<Object> handleUnreadableFile(ImportFileException exception, HttpServletRequest request) {
        return badRequest(exception.getMessage(), new ImportReport(0, 0, List.of(exception.getError())), request);
    }

    private ResponseEntity<Object> badRequest(String message, ImportReport report, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ImportErrorResponse.badRequest(Instant.now(clock), message, request.getRequestURI(), report));
    }
}
