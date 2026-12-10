package pt.upt.studymatch.competency.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.upt.studymatch.academic.application.CourseUnitNotFoundException;
import pt.upt.studymatch.common.api.GlobalExceptionHandler;
import pt.upt.studymatch.common.config.ClockConfig;
import pt.upt.studymatch.competency.application.CourseUnitWeightService;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CourseUnitWeightController.class)
@Import({GlobalExceptionHandler.class, ClockConfig.class})
class CourseUnitWeightControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CourseUnitWeightService service;

    @Test
    void getAndPutReturnTheWeights() throws Exception {
        List<UnitWeightResponse> weights = List.of(new UnitWeightResponse("PROG_OO", "OOP", "PROG", 0.6));
        when(service.weightsOf(5L)).thenReturn(weights);
        when(service.replace(eq(5L), any())).thenReturn(weights);

        mvc.perform(get("/api/course-units/5/competencies"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].competencyCode").value("PROG_OO"))
            .andExpect(jsonPath("$[0].competencyName").value("OOP"))
            .andExpect(jsonPath("$[0].areaCode").value("PROG"))
            .andExpect(jsonPath("$[0].weight").value(0.6));
        mvc.perform(put("/api/course-units/5/competencies").contentType(MediaType.APPLICATION_JSON)
                .content("{\"weights\":[{\"competencyCode\":\"PROG_OO\",\"weight\":0.6}]}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void missingFieldsAre400() throws Exception {
        mvc.perform(put("/api/course-units/5/competencies").contentType(MediaType.APPLICATION_JSON)
                .content("{\"weights\":[{\"competencyCode\":\"\"}]}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("weight is required")));
        mvc.perform(put("/api/course-units/5/competencies").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void ruleViolationsAre400AndUnknownUnitIs404() throws Exception {
        when(service.replace(eq(5L), any())).thenThrow(new IllegalArgumentException("Unknown competencies: [NOPE]"));
        when(service.weightsOf(9L)).thenThrow(new CourseUnitNotFoundException(9L));

        mvc.perform(put("/api/course-units/5/competencies").contentType(MediaType.APPLICATION_JSON)
                .content("{\"weights\":[{\"competencyCode\":\"NOPE\",\"weight\":0.5}]}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Unknown competencies: [NOPE]"));
        mvc.perform(get("/api/course-units/9/competencies"))
            .andExpect(status().isNotFound());
    }
}
