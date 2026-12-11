package pt.upt.studymatch.grouping.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.common.api.GlobalExceptionHandler;
import pt.upt.studymatch.common.config.ClockConfig;
import pt.upt.studymatch.grouping.application.GroupGenerationNotFoundException;
import pt.upt.studymatch.grouping.application.GroupGenerationService;
import pt.upt.studymatch.grouping.application.GroupGenerationView;
import pt.upt.studymatch.grouping.application.GroupGenerationView.GroupAreaView;
import pt.upt.studymatch.grouping.application.GroupGenerationView.GroupView;
import pt.upt.studymatch.grouping.application.GroupGenerationView.MemberAreaView;
import pt.upt.studymatch.grouping.application.GroupGenerationView.MemberView;
import pt.upt.studymatch.grouping.application.GroupGenerationView.Summary;
import pt.upt.studymatch.grouping.application.GroupingContextNotFoundException;
import pt.upt.studymatch.grouping.domain.NotEnoughStudentsException;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GroupGenerationController.class)
@Import({GlobalExceptionHandler.class, ClockConfig.class})
class GroupGenerationControllerTest {

    private static final AuthenticatedUser TEACHER_1 =
        new AuthenticatedUser(2L, "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GroupGenerationService generationService;

    private static GroupGenerationView generation() {
        MemberView member = new MemberView(2L, "DEMO-B-1", "Bruno Costa",
            List.of(new MemberAreaView("DB", "Databases", null, 0.0)), "No data yet (cold start).");
        GroupView group = new GroupView(10L, 1, 78.2,
            List.of(new GroupAreaView("PROG", "Programming", 90.0)), "Covers 6 of 6 areas.", List.of(member));
        return new GroupGenerationView(1L, Instant.parse("2026-11-23T10:30:00Z"), 42L, 76.4, null, List.of(group));
    }

    @Test
    void postGeneratesAndReturns201WithLocationAndContractShape() throws Exception {
        when(generationService.generate(eq(7L), eq(42L), eq(TEACHER_1))).thenReturn(generation());

        mockMvc.perform(post("/api/grouping-contexts/7/generations")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"seed\":42}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", endsWith("/api/grouping-contexts/7/generations/1")))
            .andExpect(jsonPath("$.generatedAt").value("2026-11-23T10:30:00Z"))
            .andExpect(jsonPath("$.seed").value(42))
            .andExpect(jsonPath("$.score").value(76.4))
            .andExpect(jsonPath("$.groups[0].number").value(1))
            .andExpect(jsonPath("$.groups[0].areas[0].code").value("PROG"))
            .andExpect(jsonPath("$.groups[0].members[0].studentId").value(2))
            .andExpect(jsonPath("$.groups[0].members[0].areas[0].level").isEmpty())
            .andExpect(jsonPath("$.groups[0].members[0].explanation").exists());
    }

    @Test
    void postWithoutBodyUsesARandomSeed() throws Exception {
        when(generationService.generate(eq(7L), isNull(), eq(TEACHER_1))).thenReturn(generation());

        mockMvc.perform(post("/api/grouping-contexts/7/generations").requestAttr("studymatch.user", TEACHER_1))
            .andExpect(status().isCreated());
    }

    @Test
    void negativeSeedReturns400() throws Exception {
        mockMvc.perform(post("/api/grouping-contexts/7/generations")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"seed\":-1}"))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(generationService);
    }

    @Test
    void tooFewStudentsReturns422() throws Exception {
        when(generationService.generate(eq(7L), isNull(), eq(TEACHER_1))).thenThrow(new NotEnoughStudentsException(3, 4));

        mockMvc.perform(post("/api/grouping-contexts/7/generations")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.status").value(422))
            .andExpect(jsonPath("$.message").value("At least 4 students are needed to form groups, got 3"));
    }

    @Test
    void unknownContextReturns404() throws Exception {
        when(generationService.generate(eq(99L), isNull(), eq(TEACHER_1))).thenThrow(new GroupingContextNotFoundException(99L));

        mockMvc.perform(post("/api/grouping-contexts/99/generations").requestAttr("studymatch.user", TEACHER_1))
            .andExpect(status().isNotFound());
    }

    @Test
    void historyListsSummariesNewestFirst() throws Exception {
        when(generationService.history(7L, TEACHER_1)).thenReturn(List.of(
            new Summary(2L, Instant.parse("2026-11-24T10:00:00Z"), 71.0, 2, "Closest split used."),
            new Summary(1L, Instant.parse("2026-11-23T10:00:00Z"), 76.4, 5, null)
        ));

        mockMvc.perform(get("/api/grouping-contexts/7/generations").requestAttr("studymatch.user", TEACHER_1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(2))
            .andExpect(jsonPath("$[0].groupCount").value(2))
            .andExpect(jsonPath("$[0].warning").value("Closest split used."))
            .andExpect(jsonPath("$[1].score").value(76.4));
    }

    @Test
    void unknownGenerationReturns404() throws Exception {
        when(generationService.find(7L, 5L, TEACHER_1)).thenThrow(new GroupGenerationNotFoundException(7L, 5L));

        mockMvc.perform(get("/api/grouping-contexts/7/generations/5").requestAttr("studymatch.user", TEACHER_1))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Generation 5 not found in grouping context 7"));
    }
}
