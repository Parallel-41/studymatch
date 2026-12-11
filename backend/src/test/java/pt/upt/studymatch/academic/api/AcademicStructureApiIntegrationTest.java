package pt.upt.studymatch.academic.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import pt.upt.studymatch.auth.api.AdminSession;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** V14 and the admin endpoints of #175 against MySQL with the real Flyway migrations. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class AcademicStructureApiIntegrationTest {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("studymatch_test")
        .withUsername("studymatch")
        .withPassword("studymatch-test-password");

    @Autowired
    private TestRestTemplate restTemplate;

    @BeforeEach
    void signInAsAdmin() {
        AdminSession.signIn(restTemplate);
    }

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    private static HttpEntity<String> json(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    private ResponseEntity<JsonNode> send(HttpMethod method, String path, String body) {
        return restTemplate.exchange(path, method, json(body), JsonNode.class);
    }

    private JsonNode unit(String code) {
        JsonNode units = restTemplate.getForObject("/api/course-units", JsonNode.class);
        for (JsonNode unit : units) {
            if (unit.get("code").asText().equals(code)) {
                return unit;
            }
        }
        throw new AssertionError("No course unit " + code);
    }

    @Test
    void demoTeachersAreSeededAndLinkedToTheDemoUnits() {
        JsonNode teachers = restTemplate.getForObject("/api/teachers", JsonNode.class);
        assertEquals(List.of("teacher1@upt.pt", "teacher2@upt.pt"),
            List.of(teachers.get(0).get("email").asText(), teachers.get(1).get("email").asText()));
        long teacher1 = teachers.get(0).get("id").asLong();

        JsonNode prog1 = unit("PROG1");
        assertEquals("LEI", prog1.get("programmeCode").asText());
        assertEquals(teacher1, prog1.get("teacherIds").get(0).asLong());
    }

    @Test
    void adminCreatesAndEditsProgrammesAndCourseUnits() {
        ResponseEntity<JsonNode> programme = send(HttpMethod.POST, "/api/programmes",
            "{\"code\":\"LEGI\",\"name\":\"Engenharia e Gestão Industrial\"}");
        assertEquals(201, programme.getStatusCode().value());
        long programmeId = programme.getBody().get("id").asLong();
        assertEquals(409, send(HttpMethod.POST, "/api/programmes", "{\"code\":\"LEGI\",\"name\":\"Again\"}")
            .getStatusCode().value());
        assertEquals(200, send(HttpMethod.PUT, "/api/programmes/" + programmeId,
            "{\"code\":\"LEGI\",\"name\":\"Gestão Industrial\"}").getStatusCode().value());

        long teacherId = restTemplate.getForObject("/api/teachers", JsonNode.class).get(1).get("id").asLong();
        String body = "{\"code\":\"GEST1\",\"name\":\"Gestão I\",\"curricularYear\":1,\"semester\":1,\"ects\":6,"
            + "\"programmeId\":" + programmeId + ",\"teacherIds\":[" + teacherId + "]}";
        ResponseEntity<JsonNode> created = send(HttpMethod.POST, "/api/course-units", body);
        assertEquals(201, created.getStatusCode().value());
        long unitId = created.getBody().get("id").asLong();
        assertEquals("LEGI", unit("GEST1").get("programmeCode").asText());

        ResponseEntity<JsonNode> edited = send(HttpMethod.PUT, "/api/course-units/" + unitId,
            body.replace("\"ects\":6", "\"ects\":7").replace("[" + teacherId + "]", "[]"));
        assertEquals(200, edited.getStatusCode().value());
        assertEquals(7, unit("GEST1").get("ects").asInt());
        assertEquals(0, unit("GEST1").get("teacherIds").size());

        assertEquals(409, send(HttpMethod.POST, "/api/course-units", body).getStatusCode().value(), "same code");
        assertEquals(400, send(HttpMethod.POST, "/api/course-units",
            body.replace("GEST1", "GEST2").replace("[" + teacherId + "]", "[999]")).getStatusCode().value());
        assertEquals(404, send(HttpMethod.PUT, "/api/course-units/999999", body).getStatusCode().value());
    }

    @Test
    void theCodeOfAUnitWithWeightsCannotChange() {
        JsonNode prog1 = unit("PROG1");
        String body = "{\"code\":\"PROG1-NEW\",\"name\":\"Programação I\",\"curricularYear\":1,\"semester\":1,"
            + "\"ects\":6,\"programmeId\":1}";

        assertEquals(409, send(HttpMethod.PUT, "/api/course-units/" + prog1.get("id").asLong(), body)
            .getStatusCode().value());
        assertEquals("PROG1", unit("PROG1").get("code").asText());
    }
}
