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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** HTTP → controller → service → repository → MySQL (V9) → HTTP, with the real migrations. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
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

    private ResponseEntity<String> putParticipants(Long contextId, String body) {
        return restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/participants",
            HttpMethod.PUT,
            jsonEntity(body),
            String.class
        );
    }

    private static HttpEntity<String> jsonEntity(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    @Test
    void createsContextSavesParticipantsAndReadsThemBack() {
        List<Long> studentIds = jdbcTemplate.queryForList("SELECT id FROM student ORDER BY id LIMIT 4", Long.class);

        ResponseEntity<GroupingContextResponse> created = restTemplate.postForEntity(
            "/api/grouping-contexts",
            jsonEntity("{\"name\":\"Integration teams\",\"description\":\"#102\"}"),
            GroupingContextResponse.class
        );
        assertEquals(201, created.getStatusCode().value());
        assertNotNull(created.getBody());
        Long id = created.getBody().id();

        String ids = studentIds.toString().replace(" ", "");
        assertEquals(200, putParticipants(id, "{\"studentIds\":" + ids + "}").getStatusCode().value());

        ResponseEntity<GroupingContextResponse> read = restTemplate.getForEntity(
            "/api/grouping-contexts/" + id, GroupingContextResponse.class
        );
        assertEquals(200, read.getStatusCode().value());
        assertNotNull(read.getBody());
        assertEquals("Integration teams", read.getBody().name());
        assertEquals(studentIds, read.getBody().studentIds());

        GroupingContextResponse[] all = restTemplate.getForObject("/api/grouping-contexts", GroupingContextResponse[].class);
        assertTrue(java.util.Arrays.stream(all).anyMatch(context -> id.equals(context.id())
            && studentIds.equals(context.studentIds())));
    }

    @Test
    void rejectedParticipantChangesKeepThePreviousList() {
        Long studentId = jdbcTemplate.queryForObject("SELECT MIN(id) FROM student", Long.class);
        Long id = restTemplate.postForObject(
            "/api/grouping-contexts", jsonEntity("{\"name\":\"Rollback check\"}"), GroupingContextResponse.class
        ).id();
        putParticipants(id, "{\"studentIds\":[" + studentId + "]}");

        assertEquals(404, putParticipants(id, "{\"studentIds\":[" + studentId + ",999999]}").getStatusCode().value());
        assertEquals(400, putParticipants(id, "{\"studentIds\":[" + studentId + "," + studentId + "]}")
            .getStatusCode().value());
        assertEquals(404, putParticipants(999_999L, "{\"studentIds\":[]}").getStatusCode().value());

        GroupingContextResponse read = restTemplate.getForObject("/api/grouping-contexts/" + id, GroupingContextResponse.class);
        assertEquals(List.of(studentId), read.studentIds());
    }
}
