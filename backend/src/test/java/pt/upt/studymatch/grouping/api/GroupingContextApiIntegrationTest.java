package pt.upt.studymatch.grouping.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import pt.upt.studymatch.auth.api.AdminSession;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** HTTP -> controller -> service -> repository -> MySQL (V9/V16) -> HTTP, with the real migrations. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("security")
@Testcontainers(disabledWithoutDocker = true)
class GroupingContextApiIntegrationTest {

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

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    private String loginTeacher() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<JsonNode> response = restTemplate.postForEntity(
            "/api/auth/login",
            new HttpEntity<>("{\"email\":\"teacher1@upt.pt\",\"password\":\"studymatch\"}", headers),
            JsonNode.class
        );
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        return response.getBody().get("token").asText();
    }

    private static HttpEntity<String> bearerJson(String token, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    private static HttpEntity<Void> bearerOnly(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(headers);
    }

    private ResponseEntity<String> putParticipants(String token, Long contextId, String body) {
        return restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/participants",
            HttpMethod.PUT,
            bearerJson(token, body),
            String.class
        );
    }

    @Test
    void createsContextSavesParticipantsAndReadsThemBack() {
        String token = loginTeacher();
        List<Long> studentIds = jdbcTemplate.queryForList("SELECT id FROM student ORDER BY id LIMIT 4", Long.class);

        ResponseEntity<GroupingContextResponse> created = restTemplate.exchange(
            "/api/grouping-contexts",
            HttpMethod.POST,
            bearerJson(token, "{\"name\":\"Integration teams\",\"description\":\"#102\"}"),
            GroupingContextResponse.class
        );
        assertEquals(201, created.getStatusCode().value());
        assertNotNull(created.getBody());
        Long id = created.getBody().id();

        String ids = studentIds.toString().replace(" ", "");
        assertEquals(200, putParticipants(token, id, "{\"studentIds\":" + ids + "}").getStatusCode().value());

        ResponseEntity<GroupingContextResponse> read = restTemplate.exchange(
            "/api/grouping-contexts/" + id, HttpMethod.GET, bearerOnly(token), GroupingContextResponse.class
        );
        assertEquals(200, read.getStatusCode().value());
        assertNotNull(read.getBody());
        assertEquals("Integration teams", read.getBody().name());
        assertEquals(studentIds, read.getBody().studentIds());

        GroupingContextResponse[] all = restTemplate.exchange(
            "/api/grouping-contexts", HttpMethod.GET, bearerOnly(token), GroupingContextResponse[].class
        ).getBody();
        assertNotNull(all);
        assertTrue(java.util.Arrays.stream(all).anyMatch(context -> id.equals(context.id())
            && studentIds.equals(context.studentIds())));
    }

    @Test
    void rejectedParticipantChangesKeepThePreviousList() {
        String token = loginTeacher();
        Long studentId = jdbcTemplate.queryForObject("SELECT MIN(id) FROM student", Long.class);
        Long id = restTemplate.exchange(
            "/api/grouping-contexts", HttpMethod.POST, bearerJson(token, "{\"name\":\"Rollback check\"}"),
            GroupingContextResponse.class
        ).getBody().id();
        putParticipants(token, id, "{\"studentIds\":[" + studentId + "]}");

        assertEquals(404, putParticipants(token, id, "{\"studentIds\":[" + studentId + ",999999]}").getStatusCode().value());
        assertEquals(400, putParticipants(token, id, "{\"studentIds\":[" + studentId + "," + studentId + "]}")
            .getStatusCode().value());
        assertEquals(404, putParticipants(token, 999_999L, "{\"studentIds\":[]}").getStatusCode().value());

        GroupingContextResponse read = restTemplate.exchange(
            "/api/grouping-contexts/" + id, HttpMethod.GET, bearerOnly(token), GroupingContextResponse.class
        ).getBody();
        assertNotNull(read);
        assertEquals(List.of(studentId), read.studentIds());
    }
}
