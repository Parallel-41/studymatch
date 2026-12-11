package pt.upt.studymatch.academic.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import pt.upt.studymatch.academic.application.AcademicStructureService;
import pt.upt.studymatch.academic.application.CourseUnitNotFoundException;
import pt.upt.studymatch.academic.domain.CourseUnit;
import pt.upt.studymatch.academic.domain.DegreeProgram;
import pt.upt.studymatch.academic.domain.Teacher;
import pt.upt.studymatch.common.api.GlobalExceptionHandler;
import pt.upt.studymatch.common.config.ClockConfig;

import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AcademicStructureController.class)
@Import({GlobalExceptionHandler.class, ClockConfig.class})
class AcademicStructureControllerTest {

    private static final String UNIT_BODY = """
        {"code":"ES1","name":"Engenharia de Software I","curricularYear":2,"semester":2,"ects":6,
         "programmeId":1,"teacherIds":[1]}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AcademicStructureService service;

    private static <T> T withId(T entity, long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    private static CourseUnit es1() {
        CourseUnit unit = withId(new CourseUnit("ES1", "Engenharia de Software I", 2, 2, 6,
            withId(new DegreeProgram("LEI", "Informática"), 1L)), 40L);
        unit.assignTeachers(Set.of(withId(new Teacher("Ana", "ana@upt.pt"), 1L)));
        return unit;
    }

    @Test
    void listsProgrammesAndTeachers() throws Exception {
        when(service.programmes()).thenReturn(List.of(withId(new DegreeProgram("LEI", "Informática"), 1L)));
        when(service.teachers()).thenReturn(List.of(withId(new Teacher("Ana", "ana@upt.pt"), 3L)));

        mvc.perform(get("/api/programmes"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(1))
            .andExpect(jsonPath("$[0].code").value("LEI"))
            .andExpect(jsonPath("$[0].name").value("Informática"));
        mvc.perform(get("/api/teachers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(3))
            .andExpect(jsonPath("$[0].name").value("Ana"))
            .andExpect(jsonPath("$[0].email").value("ana@upt.pt"));
    }

    @Test
    void createProgrammeReturns201WithLocation() throws Exception {
        when(service.createProgramme(any())).thenReturn(withId(new DegreeProgram("LEGI", "Gestão"), 2L));

        mvc.perform(post("/api/programmes").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"LEGI\",\"name\":\"Gestão\"}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", endsWith("/api/programmes/2")))
            .andExpect(jsonPath("$.code").value("LEGI"));
    }

    @Test
    void blankProgrammeFieldsAre400() throws Exception {
        mvc.perform(post("/api/programmes").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\" \",\"name\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(service);
    }

    @Test
    void duplicateProgrammeCodeIs409() throws Exception {
        when(service.createProgramme(any())).thenThrow(new DataIntegrityViolationException("uk_degree_program_code"));

        mvc.perform(post("/api/programmes").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"LEI\",\"name\":\"Again\"}"))
            .andExpect(status().isConflict());
    }

    @Test
    void createCourseUnitReturns201WithProgrammeAndTeachers() throws Exception {
        when(service.createCourseUnit(any())).thenReturn(es1());

        mvc.perform(post("/api/course-units").contentType(MediaType.APPLICATION_JSON).content(UNIT_BODY))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", endsWith("/api/course-units/40")))
            .andExpect(jsonPath("$.id").value(40))
            .andExpect(jsonPath("$.code").value("ES1"))
            .andExpect(jsonPath("$.programmeCode").value("LEI"))
            .andExpect(jsonPath("$.teacherIds[0]").value(1));
    }

    @Test
    void courseUnitOutOfRangeIs400() throws Exception {
        mvc.perform(post("/api/course-units").contentType(MediaType.APPLICATION_JSON)
                .content(UNIT_BODY.replace("\"semester\":2", "\"semester\":3").replace("\"ects\":6", "\"ects\":0")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("semester must be 1 or 2")))
            .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("ects must be positive")));
        verifyNoInteractions(service);
    }

    @Test
    void updateCourseUnitAnswers200And404() throws Exception {
        when(service.updateCourseUnit(eq(40L), any())).thenReturn(es1());
        when(service.updateCourseUnit(eq(99L), any())).thenThrow(new CourseUnitNotFoundException(99L));

        mvc.perform(put("/api/course-units/40").contentType(MediaType.APPLICATION_JSON).content(UNIT_BODY))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Engenharia de Software I"));
        mvc.perform(put("/api/course-units/99").contentType(MediaType.APPLICATION_JSON).content(UNIT_BODY))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Course unit with id 99 not found"));
    }
}
