package pt.upt.studymatch.competency.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import pt.upt.studymatch.common.api.GlobalExceptionHandler;
import pt.upt.studymatch.common.config.ClockConfig;
import pt.upt.studymatch.competency.application.CatalogueEntryNotFoundException;
import pt.upt.studymatch.competency.application.CompetencyAdminService;
import pt.upt.studymatch.competency.domain.Competency;
import pt.upt.studymatch.competency.domain.CompetencyArea;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CompetencyAdminController.class)
@Import({GlobalExceptionHandler.class, ClockConfig.class})
class CompetencyAdminControllerTest {

    private static final String BODY = "{\"code\":\"PROG_FP\",\"name\":\"Functional Programming\",\"areaCode\":\"PROG\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CompetencyAdminService service;

    private static <T> T withId(T entity, long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    @Test
    void renameAreaReturnsTheArea() throws Exception {
        when(service.renameArea(eq(1L), any())).thenReturn(withId(new CompetencyArea("PROG", "Programação"), 1L));

        mvc.perform(put("/api/competency-areas/1").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Programação\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.code").value("PROG"))
            .andExpect(jsonPath("$.name").value("Programação"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        when(service.create(any())).thenReturn(withId(new Competency("PROG_FP", "Functional Programming",
            new CompetencyArea("PROG", "Programming")), 16L));

        mvc.perform(post("/api/competencies").contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", endsWith("/api/competencies/16")))
            .andExpect(jsonPath("$.id").value(16))
            .andExpect(jsonPath("$.code").value("PROG_FP"));
    }

    @Test
    void blankFieldsAre400() throws Exception {
        mvc.perform(post("/api/competencies").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"X\",\"name\":\" \"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("areaCode is required")));
        mvc.perform(put("/api/competency-areas/1").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void updateUnknownIs404AndDuplicateIs409() throws Exception {
        when(service.update(eq(99L), any())).thenThrow(new CatalogueEntryNotFoundException("Competency", 99L));
        when(service.create(any())).thenThrow(new DataIntegrityViolationException("duplicate code"));

        mvc.perform(put("/api/competencies/99").contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Competency with id 99 not found"));
        mvc.perform(post("/api/competencies").contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isConflict());
    }

    @Test
    void deleteIs204OrConflictWhenStillWeighted() throws Exception {
        doThrow(new DataIntegrityViolationException("fk_cuc_competency")).when(service).delete(2L);

        mvc.perform(delete("/api/competencies/16")).andExpect(status().isNoContent());
        mvc.perform(delete("/api/competencies/2")).andExpect(status().isConflict());
    }
}
