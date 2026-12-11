package pt.upt.studymatch.grouping.api;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Peer review inside groups (#178) on MySQL with the real migrations (V23) and the demo student accounts. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class PeerReviewApiIntegrationTest {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("studymatch_test")
        .withUsername("studymatch")
        .withPassword("studymatch-test-password");

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    private String login(String email) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<JsonNode> response = restTemplate.postForEntity("/api/auth/login",
            new HttpEntity<>("{\"email\":\"" + email + "\",\"password\":\"studymatch\"}", headers), JsonNode.class);
        assertEquals(200, response.getStatusCode().value(), email);
        return response.getBody().get("token").asText();
    }

    private ResponseEntity<JsonNode> call(String token, HttpMethod method, String path, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private static String review(long formationId, long revieweeId, int score) {
        return "{\"formationId\":" + formationId + ",\"revieweeId\":" + revieweeId + ",\"score\":" + score
            + ",\"comment\":\"Did their part.\"}";
    }

    private static JsonNode line(JsonNode summary, long studentId) {
        return StreamSupport.stream(summary.spliterator(), false)
            .filter(line -> line.get("studentId").asLong() == studentId).findFirst().orElseThrow();
    }

    @Test
    void groupMatesReviewEachOtherOnceWhileTheContextIsPublished() {
        // nine students with a demo account (V13): a group of 5 and a group of 4
        List<Map<String, Object>> accounts = jdbcTemplate.queryForList(
            "SELECT student_id, email FROM user_account WHERE role = 'STUDENT' ORDER BY student_id LIMIT 9");
        assertEquals(9, accounts.size(), "seed data needs nine student accounts");
        List<Long> ids = accounts.stream().map(row -> ((Number) row.get("student_id")).longValue()).toList();

        String teacher = login("teacher1@upt.pt");
        long contextId = call(teacher, HttpMethod.POST, "/api/grouping-contexts", "{\"name\":\"Peer review test\"}")
            .getBody().get("id").asLong();
        String context = "/api/grouping-contexts/" + contextId;
        call(teacher, HttpMethod.PUT, context + "/participants", "{\"studentIds\":" + ids.toString().replace(" ", "") + "}");
        long generationId = call(teacher, HttpMethod.POST, context + "/generations", "{\"seed\":42}")
            .getBody().get("id").asLong();
        JsonNode formation = call(teacher, HttpMethod.POST, context + "/formations",
            "{\"generationId\":" + generationId + "}").getBody();
        long formationId = formation.get("id").asLong();

        List<List<Long>> groups = new ArrayList<>();
        formation.get("groups").forEach(group -> groups.add(StreamSupport.stream(group.get("members").spliterator(), false)
            .map(member -> member.get("studentId").asLong()).toList()));
        long reviewer = groups.get(0).get(0);
        long mate = groups.get(0).get(1);
        long otherMate = groups.get(0).get(2);
        long notAMate = groups.get(1).get(0);
        String student = login(accounts.get(ids.indexOf(reviewer)).get("email").toString());
        String mateToken = login(accounts.get(ids.indexOf(mate)).get("email").toString());
        String own = "/api/students/" + reviewer + "/peer-reviews";

        // not published yet
        assertEquals(409, call(student, HttpMethod.POST, own, review(formationId, mate, 4)).getStatusCode().value());

        call(teacher, HttpMethod.POST, context + "/ready", null);
        assertEquals(200, call(teacher, HttpMethod.POST, context + "/formations/" + formationId + "/accept", null)
            .getStatusCode().value());

        ResponseEntity<JsonNode> created = call(student, HttpMethod.POST, own, review(formationId, mate, 4));
        assertEquals(201, created.getStatusCode().value());
        assertEquals(mate, created.getBody().get("revieweeId").asLong());
        assertEquals("Did their part.", created.getBody().get("comment").asText());

        // once per pair; only group mates; never oneself; 1 to 5; required fields
        assertEquals(409, call(student, HttpMethod.POST, own, review(formationId, mate, 2)).getStatusCode().value());
        assertEquals(422, call(student, HttpMethod.POST, own, review(formationId, notAMate, 3)).getStatusCode().value());
        assertEquals(422, call(student, HttpMethod.POST, own, review(formationId, reviewer, 3)).getStatusCode().value());
        assertEquals(422, call(student, HttpMethod.POST, own, review(formationId, otherMate, 6)).getStatusCode().value());
        assertEquals(400, call(student, HttpMethod.POST, own, "{\"formationId\":" + formationId + "}")
            .getStatusCode().value());
        assertEquals(404, call(student, HttpMethod.POST, own, review(999_999, mate, 3)).getStatusCode().value());

        // only the student themselves writes and reads their reviews
        assertEquals(403, call(mateToken, HttpMethod.POST, own, review(formationId, mate, 5)).getStatusCode().value());
        assertEquals(403, call(teacher, HttpMethod.POST, own, review(formationId, mate, 5)).getStatusCode().value());
        assertEquals(403, call(teacher, HttpMethod.GET, own, null).getStatusCode().value());
        JsonNode mine = call(student, HttpMethod.GET, own, null).getBody();
        assertEquals(1, mine.size());
        assertEquals(formationId, mine.get(0).get("formationId").asLong());
        assertEquals(mate, mine.get(0).get("revieweeId").asLong());

        // the owner reads the average per student, without who reviewed or the comments,
        // and only from two reviews: one alone would be what that mate wrote
        assertEquals(201, call(mateToken, HttpMethod.POST, "/api/students/" + mate + "/peer-reviews",
            review(formationId, reviewer, 2)).getStatusCode().value());
        String otherMateToken = login(accounts.get(ids.indexOf(otherMate)).get("email").toString());
        assertEquals(201, call(otherMateToken, HttpMethod.POST, "/api/students/" + otherMate + "/peer-reviews",
            review(formationId, mate, 5)).getStatusCode().value());
        ResponseEntity<JsonNode> summary = call(teacher, HttpMethod.GET, context + "/peer-reviews/summary", null);
        assertEquals(200, summary.getStatusCode().value());
        assertEquals(2, summary.getBody().size());
        summary.getBody().forEach(line -> {
            assertFalse(line.has("reviewerId"));
            assertFalse(line.has("comment"));
        });
        JsonNode mateLine = line(summary.getBody(), mate);
        assertEquals(2, mateLine.get("reviews").asLong());
        assertEquals(4.5, mateLine.get("averageScore").asDouble());
        JsonNode reviewerLine = line(summary.getBody(), reviewer);
        assertEquals(1, reviewerLine.get("reviews").asLong());
        assertTrue(reviewerLine.get("averageScore").isNull());
        assertEquals(403, call(login("teacher2@upt.pt"), HttpMethod.GET, context + "/peer-reviews/summary", null)
            .getStatusCode().value());

        // closed: no more reviews
        assertEquals(200, call(teacher, HttpMethod.POST, context + "/close", null).getStatusCode().value());
        ResponseEntity<JsonNode> closed = call(student, HttpMethod.POST, own, review(formationId, otherMate, 3));
        assertEquals(409, closed.getStatusCode().value());
        assertTrue(closed.getBody().get("message").asText().contains("PUBLISHED"));
    }
}
