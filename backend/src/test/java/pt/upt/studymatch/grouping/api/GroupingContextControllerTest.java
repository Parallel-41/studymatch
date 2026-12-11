package pt.upt.studymatch.grouping.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.common.api.GlobalExceptionHandler;
import pt.upt.studymatch.common.config.ClockConfig;
import pt.upt.studymatch.grouping.application.GroupingContextNotFoundException;
import pt.upt.studymatch.grouping.application.GroupingContextService;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.student.application.StudentNotFoundException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GroupingContextController.class)
@Import({GlobalExceptionHandler.class, ClockConfig.class})
class GroupingContextControllerTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);
    private static final AuthenticatedUser TEACHER_1 =
        new AuthenticatedUser(2L, "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GroupingContextService contextService;

    private static GroupingContext context(long id, List<Long> studentIds) {
        GroupingContext context = new GroupingContext(
            "Software project teams", "Form balanced groups for the semester project.", null, 2L, CLOCK
        );
        ReflectionTestUtils.setField(context, "id", id);
        context.replaceParticipants(studentIds);
        return context;
    }

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/grouping-contexts"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(contextService);
    }

    @Test
    void postCreatesContextAndReturns201WithLocationAndContractShape() throws Exception {
        when(contextService.create(any(), any(), isNull(), eq(TEACHER_1))).thenReturn(context(1L, List.of()));

        mockMvc.perform(post("/api/grouping-contexts")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Software project teams\",\"description\":\"Form balanced groups.\"}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", endsWith("/api/grouping-contexts/1")))
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.name").value("Software project teams"))
            .andExpect(jsonPath("$.createdAt").value("2026-11-23T10:00:00Z"))
            .andExpect(jsonPath("$.studentIds").isEmpty());
    }

    @Test
    void postWithBlankNameReturns400WithoutCallingService() throws Exception {
        mockMvc.perform(post("/api/grouping-contexts")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"  \"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").exists());

        verifyNoInteractions(contextService);
    }

    @Test
    void postWithTooLongNameReturns400() throws Exception {
        mockMvc.perform(post("/api/grouping-contexts")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + "a".repeat(121) + "\"}"))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(contextService);
    }

    @Test
    void getListsContextsWithTheirStudentIds() throws Exception {
        when(contextService.findAll(TEACHER_1)).thenReturn(List.of(context(2L, List.of(3L, 1L)), context(1L, List.of())));

        mockMvc.perform(get("/api/grouping-contexts").requestAttr("studymatch.user", TEACHER_1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(2))
            .andExpect(jsonPath("$[0].studentIds[0]").value(1))
            .andExpect(jsonPath("$[0].studentIds[1]").value(3))
            .andExpect(jsonPath("$[1].id").value(1));
    }

    @Test
    void getUnknownContextReturns404() throws Exception {
        when(contextService.findById(99L, TEACHER_1)).thenThrow(new GroupingContextNotFoundException(99L));

        mockMvc.perform(get("/api/grouping-contexts/99").requestAttr("studymatch.user", TEACHER_1))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.message").value("Grouping context with id 99 not found"));
    }

    @Test
    void putParticipantsReturnsUpdatedContext() throws Exception {
        when(contextService.replaceParticipants(eq(1L), anyList(), eq(TEACHER_1))).thenReturn(context(1L, List.of(1L, 2L)));

        mockMvc.perform(put("/api/grouping-contexts/1/participants")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentIds\":[1,2]}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.studentIds.length()").value(2));
    }

    @Test
    void putParticipantsWithoutListReturns400() throws Exception {
        mockMvc.perform(put("/api/grouping-contexts/1/participants")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(contextService);
    }

    @Test
    void putParticipantsWithDuplicateReturns400() throws Exception {
        when(contextService.replaceParticipants(eq(1L), anyList(), eq(TEACHER_1)))
            .thenThrow(new IllegalArgumentException("Student 2 appears more than once."));

        mockMvc.perform(put("/api/grouping-contexts/1/participants")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentIds\":[2,2]}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Student 2 appears more than once."));
    }

    @Test
    void putParticipantsWithUnknownStudentReturns404() throws Exception {
        when(contextService.replaceParticipants(eq(1L), anyList(), eq(TEACHER_1))).thenThrow(new StudentNotFoundException(42L));

        mockMvc.perform(put("/api/grouping-contexts/1/participants")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentIds\":[42]}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Student with id 42 not found"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(put("/api/grouping-contexts/1/participants")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentIds\":[1,"))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(contextService);
    }
}
