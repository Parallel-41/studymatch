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
import pt.upt.studymatch.grouping.application.GroupingConstraintNotFoundException;
import pt.upt.studymatch.grouping.application.GroupingConstraintService;
import pt.upt.studymatch.grouping.application.GroupingContextNotFoundException;
import pt.upt.studymatch.grouping.domain.GroupingConstraint;
import pt.upt.studymatch.grouping.domain.MatchingConstraint;

import java.util.List;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.apart;
import static pt.upt.studymatch.grouping.domain.MatchingConstraint.together;

@WebMvcTest(controllers = GroupingConstraintController.class)
@Import({GlobalExceptionHandler.class, ClockConfig.class})
class GroupingConstraintControllerTest {

    private static final AuthenticatedUser TEACHER_1 =
        new AuthenticatedUser(2L, "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GroupingConstraintService constraintService;

    private static GroupingConstraint constraint(long id, long contextId, MatchingConstraint rule) {
        GroupingConstraint entity = new GroupingConstraint(contextId, rule);
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    @Test
    void getListsConstraintsWithExpectedContractShape() throws Exception {
        when(constraintService.findAllByContext(1L, TEACHER_1)).thenReturn(List.of(
            constraint(10L, 1L, together(3L, 1L)),
            constraint(11L, 1L, apart(2L, 4L))
        ));

        mockMvc.perform(get("/api/grouping-contexts/1/constraints").requestAttr("studymatch.user", TEACHER_1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(10))
            .andExpect(jsonPath("$[0].type").value("TOGETHER"))
            .andExpect(jsonPath("$[0].studentIds[0]").value(1))
            .andExpect(jsonPath("$[0].studentIds[1]").value(3))
            .andExpect(jsonPath("$[1].type").value("APART"));
    }

    @Test
    void postCreatesConstraintAndReturns201WithLocation() throws Exception {
        when(constraintService.add(eq(1L), eq(MatchingConstraint.Type.TOGETHER), anyList(), eq(TEACHER_1)))
            .thenReturn(constraint(10L, 1L, together(1L, 2L)));

        mockMvc.perform(post("/api/grouping-contexts/1/constraints")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"TOGETHER\",\"studentIds\":[1,2]}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", endsWith("/api/grouping-contexts/1/constraints/10")))
            .andExpect(jsonPath("$.id").value(10))
            .andExpect(jsonPath("$.type").value("TOGETHER"))
            .andExpect(jsonPath("$.studentIds[0]").value(1))
            .andExpect(jsonPath("$.studentIds[1]").value(2));
    }

    @Test
    void postWithoutTypeOrStudentsReturns400WithoutCallingService() throws Exception {
        mockMvc.perform(post("/api/grouping-contexts/1/constraints")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentIds\":[]}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").exists());

        verifyNoInteractions(constraintService);
    }

    @Test
    void postContradictoryOrInvalidConstraintReturns400() throws Exception {
        when(constraintService.add(eq(1L), eq(MatchingConstraint.Type.APART), anyList(), eq(TEACHER_1)))
            .thenThrow(new IllegalArgumentException("Students 1 and 2 must be both together and apart"));

        mockMvc.perform(post("/api/grouping-contexts/1/constraints")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"APART\",\"studentIds\":[1,2]}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Students 1 and 2 must be both together and apart"));
    }

    @Test
    void postOnUnknownContextReturns404() throws Exception {
        when(constraintService.add(eq(99L), eq(MatchingConstraint.Type.TOGETHER), anyList(), eq(TEACHER_1)))
            .thenThrow(new GroupingContextNotFoundException(99L));

        mockMvc.perform(post("/api/grouping-contexts/99/constraints")
                .requestAttr("studymatch.user", TEACHER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"TOGETHER\",\"studentIds\":[1,2]}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Grouping context with id 99 not found"));
    }

    @Test
    void deleteRemovesConstraintAndReturns204() throws Exception {
        doNothing().when(constraintService).delete(1L, 10L, TEACHER_1);

        mockMvc.perform(delete("/api/grouping-contexts/1/constraints/10").requestAttr("studymatch.user", TEACHER_1))
            .andExpect(status().isNoContent());
    }

    @Test
    void deleteUnknownConstraintReturns404() throws Exception {
        doThrow(new GroupingConstraintNotFoundException(99L)).when(constraintService).delete(1L, 99L, TEACHER_1);

        mockMvc.perform(delete("/api/grouping-contexts/1/constraints/99").requestAttr("studymatch.user", TEACHER_1))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Grouping constraint with id 99 not found"));
    }
}
