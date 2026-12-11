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
import pt.upt.studymatch.grouping.application.GroupGenerationView;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Context -> participants -> generation -> read again later, on MySQL with the real migrations (V11/V16). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("security")
@Testcontainers(disabledWithoutDocker = true)
class GroupGenerationApiIntegrationTest {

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

    private Long contextWith(String token, int students) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM student ORDER BY id LIMIT ?", Long.class, students);
        assertEquals(students, ids.size(), "seed data needs at least " + students + " students");
        Long id = restTemplate.exchange(
            "/api/grouping-contexts", HttpMethod.POST, bearerJson(token, "{\"name\":\"Generation test\"}"),
            GroupingContextResponse.class
        ).getBody().id();
        restTemplate.exchange("/api/grouping-contexts/" + id + "/participants", HttpMethod.PUT,
            bearerJson(token, "{\"studentIds\":" + ids.toString().replace(" ", "") + "}"), String.class);
        return id;
    }

    private ResponseEntity<GroupGenerationView> generate(String token, Long contextId, String body) {
        return restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/generations",
            HttpMethod.POST,
            bearerJson(token, body),
            GroupGenerationView.class
        );
    }

    @Test
    void generatedGroupsArePersistedAndReadBackUnchanged() {
        String token = loginTeacher();
        Long contextId = contextWith(token, 6);

        ResponseEntity<GroupGenerationView> created = generate(token, contextId, "{\"seed\":42}");
        assertEquals(201, created.getStatusCode().value());
        GroupGenerationView generation = created.getBody();
        assertNotNull(generation);
        assertEquals(42L, generation.seed());
        assertEquals(6, generation.groups().stream().mapToInt(g -> g.members().size()).sum());
        assertNotNull(generation.warning(), "6 students cannot be split into 4-5, so a warning is expected");
        generation.groups().forEach(group -> {
            assertEquals(6, group.areas().size());
            group.members().forEach(member -> {
                assertNotNull(member.name());
                assertTrue(!member.explanation().isBlank());
            });
        });

        GroupGenerationView read = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/generations/" + generation.id(),
            HttpMethod.GET, bearerOnly(token), GroupGenerationView.class
        ).getBody();
        assertEquals(generation, read);

        GroupGenerationView again = generate(token, contextId, "{\"seed\":42}").getBody();
        assertNotNull(again);
        assertEquals(memberIds(generation), memberIds(again));

        GroupGenerationView.Summary[] history = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/generations",
            HttpMethod.GET, bearerOnly(token), GroupGenerationView.Summary[].class
        ).getBody();
        assertNotNull(history);
        assertEquals(2, history.length);
        assertEquals(again.id(), history[0].id());
        assertEquals(generation.groups().size(), history[1].groupCount());
    }

    @Test
    void tooFewStudentsGive422AndNothingIsSaved() {
        String token = loginTeacher();
        Long contextId = contextWith(token, 3);

        assertEquals(422, generate(token, contextId, "{}").getStatusCode().value());

        GroupGenerationView.Summary[] history = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/generations",
            HttpMethod.GET, bearerOnly(token), GroupGenerationView.Summary[].class
        ).getBody();
        assertNotNull(history);
        assertEquals(0, history.length);
    }

    @Test
    void generationOfAnotherContextIsNotFound() {
        String token = loginTeacher();
        Long first = contextWith(token, 4);
        Long other = contextWith(token, 4);
        Long generationId = generate(token, first, "{\"seed\":1}").getBody().id();

        ResponseEntity<String> response = restTemplate.exchange(
            "/api/grouping-contexts/" + other + "/generations/" + generationId,
            HttpMethod.GET, bearerOnly(token), String.class
        );
        assertEquals(404, response.getStatusCode().value());
    }

    @Test
    void constraintsSavedThroughTheApiAreUsedByTheGeneration() {
        String token = loginTeacher();
        Long contextId = contextWith(token, 8);
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM student ORDER BY id LIMIT 4", Long.class);
        String constraints = "/api/grouping-contexts/" + contextId + "/constraints";
        assertEquals(201, restTemplate.exchange(constraints, HttpMethod.POST,
            bearerJson(token, "{\"type\":\"TOGETHER\",\"studentIds\":[" + ids.get(0) + "," + ids.get(1) + "]}"), String.class)
            .getStatusCode().value());
        assertEquals(201, restTemplate.exchange(constraints, HttpMethod.POST,
            bearerJson(token, "{\"type\":\"APART\",\"studentIds\":[" + ids.get(2) + "," + ids.get(3) + "]}"), String.class)
            .getStatusCode().value());

        GroupGenerationView generation = generate(token, contextId, "{\"seed\":7}").getBody();

        assertNotNull(generation);
        assertEquals(groupOf(generation, ids.get(0)), groupOf(generation, ids.get(1)));
        assertTrue(groupOf(generation, ids.get(2)) != groupOf(generation, ids.get(3)));
    }

    private static int groupOf(GroupGenerationView generation, long studentId) {
        return generation.groups().stream()
            .filter(g -> g.members().stream().anyMatch(m -> m.studentId() == studentId))
            .findFirst().orElseThrow().number();
    }

    private static List<List<Long>> memberIds(GroupGenerationView generation) {
        return generation.groups().stream()
            .map(g -> g.members().stream().map(GroupGenerationView.MemberView::studentId).toList())
            .toList();
    }
}
