package pt.upt.studymatch.grouping.api;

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

/** HTTP -> controller -> service -> repository -> MySQL (V12) -> HTTP, with real Flyway migrations. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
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

    private static HttpEntity<String> jsonEntity(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    @Test
    void createsReadsValidatesAndDeletesConstraintsAgainstMySql() {
        List<Long> studentIds = jdbcTemplate.queryForList("SELECT id FROM student ORDER BY id LIMIT 4", Long.class);
        Long s1 = studentIds.get(0);
        Long s2 = studentIds.get(1);
        Long s3 = studentIds.get(2);
        Long s4 = studentIds.get(3);

        Long contextId = restTemplate.postForObject(
            "/api/grouping-contexts",
            jsonEntity("{\"name\":\"Constraints integration\",\"description\":\"#114\"}"),
            GroupingContextResponse.class
        ).id();

        String participantsBody = "{\"studentIds\":[" + s1 + "," + s2 + "," + s3 + "]}";
        assertEquals(200, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/participants",
            HttpMethod.PUT,
            jsonEntity(participantsBody),
            String.class
        ).getStatusCode().value());

        // 1. Add TOGETHER(s1, s2) -> 201
        ResponseEntity<GroupingConstraintResponse> created = restTemplate.postForEntity(
            "/api/grouping-contexts/" + contextId + "/constraints",
            jsonEntity("{\"type\":\"TOGETHER\",\"studentIds\":[" + s1 + "," + s2 + "]}"),
            GroupingConstraintResponse.class
        );
        assertEquals(201, created.getStatusCode().value());
        assertNotNull(created.getBody());
        assertEquals(MatchingConstraint.Type.TOGETHER, created.getBody().type());
        assertEquals(List.of(s1, s2), created.getBody().studentIds());
        Long constraintId = created.getBody().id();

        // 2. Non-participant s4 -> 400
        assertEquals(400, restTemplate.postForEntity(
            "/api/grouping-contexts/" + contextId + "/constraints",
            jsonEntity("{\"type\":\"APART\",\"studentIds\":[" + s1 + "," + s4 + "]}"),
            String.class
        ).getStatusCode().value());

        // 3. Contradiction APART(s1, s2) -> 400
        assertEquals(400, restTemplate.postForEntity(
            "/api/grouping-contexts/" + contextId + "/constraints",
            jsonEntity("{\"type\":\"APART\",\"studentIds\":[" + s1 + "," + s2 + "]}"),
            String.class
        ).getStatusCode().value());

        // 4. GET lists the single valid constraint
        GroupingConstraintResponse[] listed = restTemplate.getForObject(
            "/api/grouping-contexts/" + contextId + "/constraints",
            GroupingConstraintResponse[].class
        );
        assertNotNull(listed);
        assertEquals(1, listed.length);
        assertEquals(constraintId, listed[0].id());

        // 5. DELETE -> 204 and list becomes empty
        assertEquals(204, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints/" + constraintId,
            HttpMethod.DELETE,
            HttpEntity.EMPTY,
            Void.class
        ).getStatusCode().value());

        GroupingConstraintResponse[] afterDelete = restTemplate.getForObject(
            "/api/grouping-contexts/" + contextId + "/constraints",
            GroupingConstraintResponse[].class
        );
        assertNotNull(afterDelete);
        assertEquals(0, afterDelete.length);
    }

    @Test
    void removingParticipantDeletesConstraintsReferencingThatStudent() {
        List<Long> studentIds = jdbcTemplate.queryForList("SELECT id FROM student ORDER BY id LIMIT 3", Long.class);
        Long s1 = studentIds.get(0);
        Long s2 = studentIds.get(1);
        Long s3 = studentIds.get(2);

        Long contextId = restTemplate.postForObject(
            "/api/grouping-contexts",
            jsonEntity("{\"name\":\"Remove participant cleanup\",\"description\":\"#114\"}"),
            GroupingContextResponse.class
        ).id();

        restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/participants",
            HttpMethod.PUT,
            jsonEntity("{\"studentIds\":[" + s1 + "," + s2 + "," + s3 + "]}"),
            String.class
        );

        Long keptConstraintId = restTemplate.postForEntity(
            "/api/grouping-contexts/" + contextId + "/constraints",
            jsonEntity("{\"type\":\"TOGETHER\",\"studentIds\":[" + s1 + "," + s2 + "]}"),
            GroupingConstraintResponse.class
        ).getBody().id();

        restTemplate.postForEntity(
            "/api/grouping-contexts/" + contextId + "/constraints",
            jsonEntity("{\"type\":\"APART\",\"studentIds\":[" + s2 + "," + s3 + "]}"),
            GroupingConstraintResponse.class
        );

        // Remove s3 from participants -> APART(s2, s3) must be deleted, TOGETHER(s1, s2) kept
        assertEquals(200, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/participants",
            HttpMethod.PUT,
            jsonEntity("{\"studentIds\":[" + s1 + "," + s2 + "]}"),
            String.class
        ).getStatusCode().value());

        GroupingConstraintResponse[] remaining = restTemplate.getForObject(
            "/api/grouping-contexts/" + contextId + "/constraints",
            GroupingConstraintResponse[].class
        );
        assertNotNull(remaining);
        assertEquals(1, remaining.length);
        assertEquals(keptConstraintId, remaining[0].id());
        assertEquals(List.of(s1, s2), remaining[0].studentIds());
    }
}
