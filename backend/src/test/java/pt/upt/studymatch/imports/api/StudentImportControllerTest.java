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
import pt.upt.studymatch.imports.domain.ImportError;
import pt.upt.studymatch.imports.domain.ImportFileException;
import pt.upt.studymatch.student.application.DuplicateStudentException;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = StudentImportController.class)
@Import({GlobalExceptionHandler.class, ClockConfig.class})
class StudentImportControllerTest {

    private static final MockMultipartFile FILE = new MockMultipartFile("file", "x".getBytes());
    private static final ImportReport GOOD = new ImportReport(2, 2, List.of());
    private static final ImportReport BAD = new ImportReport(2, 1, List.of(
        new ImportError(3, "email", ImportError.Code.INVALID, "email is not valid.")));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StudentImportService service;

    @Test
    void thePreviewAnswersTheReportEvenWithErrors() throws Exception {
        when(service.preview(FILE.getBytes())).thenReturn(BAD);

        mockMvc.perform(multipart("/api/imports/students/preview").file(FILE))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rows").value(2))
            .andExpect(jsonPath("$.valid").value(1))
            .andExpect(jsonPath("$.errors", hasSize(1)))
            .andExpect(jsonPath("$.errors[0].line").value(3))
            .andExpect(jsonPath("$.errors[0].field").value("email"))
            .andExpect(jsonPath("$.errors[0].code").value("INVALID"))
            .andExpect(jsonPath("$.errors[0].message").value("email is not valid."));
    }

    @Test
    void theImportAnswers201WithTheNumberOfStudents() throws Exception {
        when(service.importStudents(FILE.getBytes())).thenReturn(GOOD);

        mockMvc.perform(multipart("/api/imports/students").file(FILE))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.created").value(2));
    }

    @Test
    void anImportWithErrorsAnswers400WithTheSameList() throws Exception {
        when(service.importStudents(any())).thenReturn(BAD);

        mockMvc.perform(multipart("/api/imports/students").file(FILE))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.timestamp").exists())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.error").value("Bad Request"))
            .andExpect(jsonPath("$.message").value("The file has errors, so no student was imported."))
            .andExpect(jsonPath("$.path").value("/api/imports/students"))
            .andExpect(jsonPath("$.rows").value(2))
            .andExpect(jsonPath("$.valid").value(1))
            .andExpect(jsonPath("$.errors[0].line").value(3));
    }

    @Test
    void aFileThatCannotBeReadAnswers400WithTheReason() throws Exception {
        when(service.preview(any())).thenThrow(new ImportFileException(
            new ImportError(1, null, ImportError.Code.EMPTY_FILE, "The file is empty.")));

        mockMvc.perform(multipart("/api/imports/students/preview").file(FILE))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("The file is empty."))
            .andExpect(jsonPath("$.path").value("/api/imports/students/preview"))
            .andExpect(jsonPath("$.errors[0].code").value("EMPTY_FILE"));
    }

    @Test
    void aStudentCreatedMeanwhileAnswers409() throws Exception {
        when(service.importStudents(any())).thenThrow(new DuplicateStudentException());

        mockMvc.perform(multipart("/api/imports/students").file(FILE)).andExpect(status().isConflict());
    }

    @Test
    void theFileIsRequired() throws Exception {
        mockMvc.perform(multipart("/api/imports/students")).andExpect(status().isBadRequest());
    }

    @Test
    void aRequestThatIsNotAFormAnswers4xx() throws Exception {
        mockMvc.perform(post("/api/imports/students").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void aFileOverTheLimitAnswers400() throws Exception {
        when(service.preview(any())).thenThrow(new MaxUploadSizeExceededException(1024));

        mockMvc.perform(multipart("/api/imports/students/preview").file(FILE))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("The file must not be larger than 1 MB."));
    }
}
