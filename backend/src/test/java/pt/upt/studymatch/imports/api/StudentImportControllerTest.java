package pt.upt.studymatch.imports.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import pt.upt.studymatch.common.api.GlobalExceptionHandler;
import pt.upt.studymatch.common.config.ClockConfig;
import pt.upt.studymatch.imports.application.ImportReport;
import pt.upt.studymatch.imports.application.StudentImportService;
import pt.upt.studymatch.imports.application.StudentImportService.ImportOutcome;
import pt.upt.studymatch.imports.application.StudentImportService.ImportedCredential;
import pt.upt.studymatch.imports.domain.ImportError;
import pt.upt.studymatch.imports.domain.ImportFileException;
import pt.upt.studymatch.student.application.DuplicateStudentException;
import java.util.List;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = StudentImportController.class)
@Import({GlobalExceptionHandler.class, ClockConfig.class})
class StudentImportControllerTest {
    private static final MockMultipartFile FILE = new MockMultipartFile("file", "x".getBytes());
    private static final ImportReport GOOD = new ImportReport(2, 2, List.of());
    private static final ImportReport BAD = new ImportReport(2, 1, List.of(new ImportError(3, "email", ImportError.Code.INVALID, "email is not valid.")));

    @Autowired private MockMvc mockMvc;
    @MockitoBean private StudentImportService service;

    @Test void thePreviewAnswersTheReportEvenWithErrors() throws Exception {
        when(service.preview(FILE.getBytes())).thenReturn(BAD);
        mockMvc.perform(multipart("/api/imports/students/preview").file(FILE)).andExpect(status().isOk()).andExpect(jsonPath("$.rows").value(2));
    }

    @Test void theImportAnswers201WithInitialPasswords() throws Exception {
        when(service.importStudentsWithPasswords(FILE.getBytes())).thenReturn(
            new ImportOutcome(GOOD, List.of(new ImportedCredential("a1", "ana@upt.pt", "P1#2026"), new ImportedCredential("a2", "rui@upt.pt", "P2#2026"))));
        mockMvc.perform(multipart("/api/imports/students").file(FILE))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.created").value(2))
            .andExpect(jsonPath("$.initialPasswords", hasSize(2)))
            .andExpect(jsonPath("$.initialPasswords[0].initialPassword").value("P1#2026"));
    }

    @Test void anImportWithErrorsAnswers400() throws Exception {
        when(service.importStudentsWithPasswords(any())).thenReturn(new ImportOutcome(BAD, List.of()));
        mockMvc.perform(multipart("/api/imports/students").file(FILE)).andExpect(status().isBadRequest());
    }

    @Test void aFileThatCannotBeReadAnswers400() throws Exception {
        when(service.preview(any())).thenThrow(new ImportFileException(new ImportError(1, null, ImportError.Code.EMPTY_FILE, "The file is empty.")));
        mockMvc.perform(multipart("/api/imports/students/preview").file(FILE)).andExpect(status().isBadRequest());
    }

    @Test void aStudentCreatedMeanwhileAnswers409() throws Exception {
        when(service.importStudentsWithPasswords(any())).thenThrow(new DuplicateStudentException());
        mockMvc.perform(multipart("/api/imports/students").file(FILE)).andExpect(status().isConflict());
    }

    @Test void theFileIsRequired() throws Exception {
        mockMvc.perform(multipart("/api/imports/students")).andExpect(status().isBadRequest());
    }

    @Test void aRequestThatIsNotAFormAnswers4xx() throws Exception {
        mockMvc.perform(post("/api/imports/students").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnsupportedMediaType());
    }

    @Test void aFileOverTheLimitAnswers413() throws Exception {
        when(service.preview(any())).thenThrow(new MaxUploadSizeExceededException(1024));
        mockMvc.perform(multipart("/api/imports/students/preview").file(FILE)).andExpect(status().isPayloadTooLarge());
    }
}
