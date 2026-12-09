package pt.upt.studymatch.auth.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The access rules of #173 with the demo accounts of V13, the real controllers and the filter switched on. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("security")
@Testcontainers(disabledWithoutDocker = true)
class AccessRulesApiIntegrationTest {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("studymatch_test")
        .withUsername("studymatch")
        .withPassword("studymatch-test-password");

    private static final String NEW_STUDENT = """
        {"number":"AR-%s","name":"Access Rules","email":"ar-%s@upt.pt","registrationYear":2025,"degreeProgramCode":"LEI"}""";

    @Autowired
    private TestRestTemplate restTemplate;

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Test
    void aStudentSeesOnlyTheirOwnData() {
        JsonNode login = login("v10.s01@upt.pt");
        String token = login.get("token").asText();
        long own = login.get("user").get("studentId").asLong();
        long other = own + 1;

        assertEquals(200, call(HttpMethod.GET, "/api/students/" + own + "/profile", token, null));
        assertEquals(200, call(HttpMethod.GET, "/api/students/" + own + "/history", token, null));
        assertEquals(200, call(HttpMethod.GET, "/api/competencies", token, null));
        assertEquals(403, call(HttpMethod.GET, "/api/students/" + other + "/profile", token, null));
        assertEquals(403, call(HttpMethod.GET, "/api/students", token, null));
        assertEquals(403, call(HttpMethod.GET, "/api/grouping-contexts", token, null));
        assertEquals(403, call(HttpMethod.POST, "/api/students", token, NEW_STUDENT.formatted("S", "s")));
    }

    @Test
    void aTeacherReadsStudentsAndWorksOnContextsButChangesNoAdminData() {
        String token = login("teacher1@upt.pt").get("token").asText();

        assertEquals(200, call(HttpMethod.GET, "/api/students", token, null));
        assertEquals(200, call(HttpMethod.GET, "/api/grouping-contexts", token, null));
        assertEquals(201, call(HttpMethod.POST, "/api/grouping-contexts", token,
            "{\"name\":\"Teacher context\",\"description\":\"#173\"}"));
        assertEquals(403, call(HttpMethod.POST, "/api/students", token, NEW_STUDENT.formatted("T", "t")));
    }

    @Test
    void theAdminChangesAdminDataAndA403LooksLikeEveryOtherError() {
        String admin = login("admin@upt.pt").get("token").asText();
        assertEquals(201, call(HttpMethod.POST, "/api/students", admin, NEW_STUDENT.formatted("A", "a")));

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(login("teacher2@upt.pt").get("token").asText());
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<JsonNode> forbidden = restTemplate.exchange("/api/students", HttpMethod.POST,
            new HttpEntity<>(NEW_STUDENT.formatted("F", "f"), headers), JsonNode.class);
        assertEquals(403, forbidden.getStatusCode().value());
        assertEquals("Forbidden", forbidden.getBody().get("error").asText());
        assertEquals("/api/students", forbidden.getBody().get("path").asText());
    }

    private JsonNode login(String email) {
        ResponseEntity<JsonNode> response = restTemplate.postForEntity(
            "/api/auth/login", Map.of("email", email, "password", "studymatch"), JsonNode.class);
        assertEquals(200, response.getStatusCode().value(), "sign-in of " + email);
        return response.getBody();
    }

    private int call(HttpMethod method, String path, String token, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(path, method, new HttpEntity<>(body, headers), String.class)
            .getStatusCode().value();
    }
}
