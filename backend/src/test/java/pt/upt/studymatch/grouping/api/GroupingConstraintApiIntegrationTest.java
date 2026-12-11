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
import pt.upt.studymatch.grouping.domain.MatchingConstraint;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** HTTP -> controller -> service -> repository -> MySQL (V12/V16) -> HTTP, with real Flyway migrations. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("security")
@Testcontainers(disabledWithoutDocker = true)
class GroupingConstraintApiIntegrationTest {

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

    @Test
    void createsReadsValidatesAndDeletesConstraintsAgainstMySql() {
        String token = loginTeacher();
        List<Long> studentIds = jdbcTemplate.queryForList("SELECT id FROM student ORDER BY id LIMIT 4", Long.class);
        Long s1 = studentIds.get(0);
        Long s2 = studentIds.get(1);
        Long s3 = studentIds.get(2);
        Long s4 = studentIds.get(3);

        Long contextId = restTemplate.exchange(
            "/api/grouping-contexts",
            HttpMethod.POST,
            bearerJson(token, "{\"name\":\"Constraints integration\",\"description\":\"#114\"}"),
            GroupingContextResponse.class
        ).getBody().id();

        String participantsBody = "{\"studentIds\":[" + s1 + "," + s2 + "," + s3 + "]}";
        assertEquals(200, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/participants",
            HttpMethod.PUT,
            bearerJson(token, participantsBody),
            String.class
        ).getStatusCode().value());

        ResponseEntity<GroupingConstraintResponse> created = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints",
            HttpMethod.POST,
            bearerJson(token, "{\"type\":\"TOGETHER\",\"studentIds\":[" + s1 + "," + s2 + "]}"),
            GroupingConstraintResponse.class
        );
        assertEquals(201, created.getStatusCode().value());
        assertNotNull(created.getBody());
        assertEquals(MatchingConstraint.Type.TOGETHER, created.getBody().type());
        assertEquals(List.of(s1, s2), created.getBody().studentIds());
        Long constraintId = created.getBody().id();

        assertEquals(400, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints",
            HttpMethod.POST,
            bearerJson(token, "{\"type\":\"APART\",\"studentIds\":[" + s1 + "," + s4 + "]}"),
            String.class
        ).getStatusCode().value());

        assertEquals(400, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints",
            HttpMethod.POST,
            bearerJson(token, "{\"type\":\"APART\",\"studentIds\":[" + s1 + "," + s2 + "]}"),
            String.class
        ).getStatusCode().value());

        GroupingConstraintResponse[] listed = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints",
            HttpMethod.GET,
            bearerOnly(token),
            GroupingConstraintResponse[].class
        ).getBody();
        assertNotNull(listed);
        assertEquals(1, listed.length);
        assertEquals(constraintId, listed[0].id());

        assertEquals(204, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints/" + constraintId,
            HttpMethod.DELETE,
            bearerOnly(token),
            Void.class
        ).getStatusCode().value());

        GroupingConstraintResponse[] afterDelete = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints",
            HttpMethod.GET,
            bearerOnly(token),
            GroupingConstraintResponse[].class
        ).getBody();
        assertNotNull(afterDelete);
        assertEquals(0, afterDelete.length);
    }

    @Test
    void removingParticipantDeletesConstraintsReferencingThatStudent() {
        String token = loginTeacher();
        List<Long> studentIds = jdbcTemplate.queryForList("SELECT id FROM student ORDER BY id LIMIT 3", Long.class);
        Long s1 = studentIds.get(0);
        Long s2 = studentIds.get(1);
        Long s3 = studentIds.get(2);

        Long contextId = restTemplate.exchange(
            "/api/grouping-contexts",
            HttpMethod.POST,
            bearerJson(token, "{\"name\":\"Remove participant cleanup\",\"description\":\"#114\"}"),
            GroupingContextResponse.class
        ).getBody().id();

        restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/participants",
            HttpMethod.PUT,
            bearerJson(token, "{\"studentIds\":[" + s1 + "," + s2 + "," + s3 + "]}"),
            String.class
        );

        Long keptConstraintId = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints",
            HttpMethod.POST,
            bearerJson(token, "{\"type\":\"TOGETHER\",\"studentIds\":[" + s1 + "," + s2 + "]}"),
            GroupingConstraintResponse.class
        ).getBody().id();

        restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints",
            HttpMethod.POST,
            bearerJson(token, "{\"type\":\"APART\",\"studentIds\":[" + s2 + "," + s3 + "]}"),
            GroupingConstraintResponse.class
        );

        assertEquals(200, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/participants",
            HttpMethod.PUT,
            bearerJson(token, "{\"studentIds\":[" + s1 + "," + s2 + "]}"),
            String.class
        ).getStatusCode().value());

        GroupingConstraintResponse[] remaining = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints",
            HttpMethod.GET,
            bearerOnly(token),
            GroupingConstraintResponse[].class
        ).getBody();
        assertNotNull(remaining);
        assertEquals(1, remaining.length);
        assertEquals(keptConstraintId, remaining[0].id());
        assertEquals(List.of(s1, s2), remaining[0].studentIds());
    }
}
