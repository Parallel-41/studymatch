package pt.upt.studymatch.academic.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.upt.studymatch.academic.application.EnrolmentNotFoundException;
import pt.upt.studymatch.academic.application.TrajectoryApiService;
import pt.upt.studymatch.academic.domain.AssessmentSeason;
import pt.upt.studymatch.common.api.GlobalExceptionHandler;
import pt.upt.studymatch.common.config.ClockConfig;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = TrajectoryController.class)
@Import({GlobalExceptionHandler.class, ClockConfig.class})
class TrajectoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TrajectoryApiService service;

    private static TrajectoryResponse.EnrolmentView sampleView(String status, Instant withdrawnAt) {
        return new TrajectoryResponse.EnrolmentView(
            10L, "PROG1", "Programming I", 1, 1, 6, "2024/25", status, withdrawnAt, 15,
            List.of(new TrajectoryResponse.AttemptView(5L, "NORMAL", 15, LocalDate.of(2025, 1, 20)))
        );
    }

    @Test
    void getTrajectoryReturnsSummaryAndYears() throws Exception {
        TrajectoryResponse response = new TrajectoryResponse(
            new TrajectoryResponse.Summary(6, 15.0, 1, 0),
            List.of(new TrajectoryResponse.Year("2024/25",
                List.of(new TrajectoryResponse.Semester(1, List.of(sampleView("PASSED", null))))))
        );
        when(service.trajectory(1L)).thenReturn(response);

        mockMvc.perform(get("/api/students/1/trajectory"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.summary.completedEcts").value(6))
            .andExpect(jsonPath("$.years[0].academicYear").value("2024/25"));
    }

    @Test
    void createEnrolmentReturns201WhenNewAnd200WhenExisting() throws Exception {
        CreateEnrolmentRequest req = new CreateEnrolmentRequest("PROG1", "2024/25");
        when(service.createEnrolment(1L, req))
            .thenReturn(new TrajectoryApiService.EnrolmentCreationResult(sampleView("ENROLLED", null), true))
            .thenReturn(new TrajectoryApiService.EnrolmentCreationResult(sampleView("ENROLLED", null), false));

        mockMvc.perform(post("/api/students/1/enrolments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"courseUnitCode\":\"PROG1\",\"academicYear\":\"2024/25\"}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/enrolments/10"));

        mockMvc.perform(post("/api/students/1/enrolments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"courseUnitCode\":\"PROG1\",\"academicYear\":\"2024/25\"}"))
            .andExpect(status().isOk());
    }

    @Test
    void withdrawAndDeleteEnrolmentAndAttemptLifecycle() throws Exception {
        Instant now = Instant.parse("2026-12-09T12:00:00Z");
        when(service.withdrawEnrolment(10L)).thenReturn(sampleView("WITHDRAWN", now));

        EnrolmentAttemptRequest attemptReq = new EnrolmentAttemptRequest(
            AssessmentSeason.NORMAL, 15, LocalDate.of(2025, 1, 20)
        );
        TrajectoryResponse.AttemptView attemptView =
            new TrajectoryResponse.AttemptView(5L, "NORMAL", 15, LocalDate.of(2025, 1, 20));
        when(service.addAttempt(10L, attemptReq)).thenReturn(attemptView);
        when(service.updateAttempt(10L, 5L, attemptReq)).thenReturn(attemptView);

        mockMvc.perform(post("/api/enrolments/10/withdraw"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("WITHDRAWN"));

        mockMvc.perform(post("/api/enrolments/10/attempts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"season\":\"NORMAL\",\"grade\":15,\"date\":\"2025-01-20\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(5));

        mockMvc.perform(put("/api/enrolments/10/attempts/5")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"season\":\"NORMAL\",\"grade\":15,\"date\":\"2025-01-20\"}"))
            .andExpect(status().isOk());

        mockMvc.perform(delete("/api/enrolments/10/attempts/5"))
            .andExpect(status().isNoContent());
        verify(service).deleteAttempt(10L, 5L);

        mockMvc.perform(delete("/api/enrolments/10"))
            .andExpect(status().isNoContent());
        verify(service).deleteEnrolment(10L);
    }

    @Test
    void missingEnrolmentReturns404ApiError() throws Exception {
        when(service.withdrawEnrolment(99L)).thenThrow(new EnrolmentNotFoundException(99L));

        mockMvc.perform(post("/api/enrolments/99/withdraw"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404));
    }
}
