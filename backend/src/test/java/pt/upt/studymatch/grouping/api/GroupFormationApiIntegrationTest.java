package pt.upt.studymatch.grouping.api;

import com.fasterxml.jackson.databind.JsonNode;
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
import pt.upt.studymatch.grouping.application.GroupFormationView;
import pt.upt.studymatch.grouping.application.GroupGenerationView;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Generation -> formation -> moves -> accept, on MySQL with the real migrations (V20, #192). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("security")
@Testcontainers(disabledWithoutDocker = true)
class GroupFormationApiIntegrationTest {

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
            "/api/grouping-contexts", HttpMethod.POST, bearerJson(token, "{\"name\":\"Formation test\"}"),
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

    private <T> ResponseEntity<T> post(String token, String path, String body, Class<T> type) {
        return restTemplate.exchange(path, HttpMethod.POST, bearerJson(token, body), type);
    }

    /** Nine students: the generation has a group of 5 and a group of 4. */
    private GroupFormationView formation(String token) {
        Long contextId = contextWith(token, 9);
        Long generationId = generate(token, contextId, "{\"seed\":42}").getBody().id();
        ResponseEntity<GroupFormationView> created = post(token, "/api/grouping-contexts/" + contextId + "/formations",
            "{\"generationId\":" + generationId + "}", GroupFormationView.class);
        assertEquals(201, created.getStatusCode().value());
        return created.getBody();
    }

    private static List<Long> ids(GroupGenerationView.GroupView group) {
        return group.members().stream().map(GroupGenerationView.MemberView::studentId).sorted().toList();
    }

    private static String moveBody(long studentId, int toGroup) {
        return "{\"studentId\":" + studentId + ",\"toGroup\":" + toGroup + "}";
    }

    @Test
    void aFormationCopiesTheGenerationAndMovesRecomputeTheScore() {
        String token = loginTeacher();
        GroupFormationView formation = formation(token);
        String base = "/api/grouping-contexts/" + formation.contextId() + "/formations/" + formation.id();
        GroupGenerationView generation = restTemplate.exchange(
            "/api/grouping-contexts/" + formation.contextId() + "/generations/" + formation.generationId(),
            HttpMethod.GET, bearerOnly(token), GroupGenerationView.class).getBody();
        assertEquals(List.of(5, 4), formation.groups().stream().map(group -> group.members().size()).toList());
        for (int i = 0; i < 2; i++) {
            assertEquals(ids(generation.groups().get(i)), ids(formation.groups().get(i)));
        }
        assertEquals(generation.score(), formation.score(), 0.5, "same groups, same score (rounding aside)");

        Long mover = formation.groups().get(0).members().get(0).studentId();
        ResponseEntity<GroupFormationView> moved = post(token, base + "/moves", moveBody(mover, 2),
            GroupFormationView.class);
        assertEquals(200, moved.getStatusCode().value());
        assertEquals(List.of(4, 5), moved.getBody().groups().stream().map(group -> group.members().size()).toList());
        assertTrue(moved.getBody().groups().get(1).members().stream().anyMatch(member -> member.studentId().equals(mover)));
        assertEquals(moved.getBody(), restTemplate.exchange(base, HttpMethod.GET, bearerOnly(token),
            GroupFormationView.class).getBody());

        // the generation itself never changes (#157)
        assertEquals(generation, restTemplate.exchange(
            "/api/grouping-contexts/" + formation.contextId() + "/generations/" + formation.generationId(),
            HttpMethod.GET, bearerOnly(token), GroupGenerationView.class).getBody());
    }

    @Test
    void theSettingsOfAContextShapeItsNextGeneration() {
        String token = loginTeacher();
        Long contextId = contextWith(token, 9);
        String settings = "/api/grouping-contexts/" + contextId + "/settings";
        assertEquals("{\"minGroupSize\":4,\"maxGroupSize\":5,\"coverageWeight\":1.0,\"balanceWeight\":0.5}",
            restTemplate.exchange(settings, HttpMethod.GET, bearerOnly(token), String.class).getBody());

        ResponseEntity<String> changed = restTemplate.exchange(settings, HttpMethod.PUT, bearerJson(token,
            "{\"minGroupSize\":2,\"maxGroupSize\":3,\"coverageWeight\":1,\"balanceWeight\":0}"), String.class);
        assertEquals(200, changed.getStatusCode().value());
        assertEquals(List.of(3, 3, 3), generate(token, contextId, "{\"seed\":42}").getBody().groups().stream()
            .map(group -> group.members().size()).toList());

        for (String wrong : List.of(
            "{\"minGroupSize\":4,\"maxGroupSize\":3,\"coverageWeight\":1,\"balanceWeight\":0.5}",
            "{\"minGroupSize\":1,\"maxGroupSize\":3,\"coverageWeight\":1,\"balanceWeight\":0.5}",
            "{\"minGroupSize\":2,\"maxGroupSize\":3,\"coverageWeight\":0,\"balanceWeight\":0.5}",
            "{\"minGroupSize\":2,\"maxGroupSize\":3,\"balanceWeight\":0.5}")) {
            assertEquals(400, restTemplate.exchange(settings, HttpMethod.PUT, bearerJson(token, wrong), String.class)
                .getStatusCode().value(), wrong);
        }
    }

    @Test
    void aMoveThatBreaksTheSizesGives422() {
        String token = loginTeacher();
        GroupFormationView formation = formation(token);
        Long fromSmallGroup = formation.groups().get(1).members().get(0).studentId();
        ResponseEntity<String> response = post(token, "/api/grouping-contexts/" + formation.contextId()
            + "/formations/" + formation.id() + "/moves", moveBody(fromSmallGroup, 1), String.class);
        assertEquals(422, response.getStatusCode().value());
    }

    @Test
    void acceptingPublishesTheContextAndFreezesTheFormation() {
        String token = loginTeacher();
        GroupFormationView formation = formation(token);
        String context = "/api/grouping-contexts/" + formation.contextId();
        String base = context + "/formations/" + formation.id();

        assertEquals(409, post(token, base + "/accept", "", String.class).getStatusCode().value(),
            "a DRAFT context cannot be published");
        assertEquals(200, post(token, context + "/ready", "", String.class).getStatusCode().value());
        ResponseEntity<GroupFormationView> accepted = post(token, base + "/accept", "", GroupFormationView.class);
        assertEquals(200, accepted.getStatusCode().value());
        assertNotNull(accepted.getBody().acceptedAt());
        assertEquals("PUBLISHED", restTemplate.exchange(context, HttpMethod.GET, bearerOnly(token),
            GroupingContextResponse.class).getBody().status().name());

        Long mover = formation.groups().get(0).members().get(0).studentId();
        assertEquals(409, post(token, base + "/moves", moveBody(mover, 2), String.class).getStatusCode().value());

        // the student now sees the accepted group, with the explanation
        JsonNode mine = groupLine(token, mover, formation.contextId());
        assertNotNull(mine, "the published context is listed");
        assertEquals(formation.id().longValue(), mine.get("formationId").asLong());
        assertEquals(1, mine.get("groupNumber").asInt());
        assertTrue(mine.get("groupExplanation").asText().startsWith("Covers"));
        assertTrue(mine.hasNonNull("explanation"));
        // group mates: name only, no levels or explanations (#241 review)
        assertEquals(List.of("name", "number", "studentId"),
            sortedFields(mine.get("members").get(0)));

        assertEquals(404, restTemplate.exchange("/api/students/999999/groups", HttpMethod.GET, bearerOnly(token),
            String.class).getStatusCode().value());

        // unpublished: hidden; accepted again: only the newer formation counts
        assertEquals(200, post(token, context + "/unpublish", "", String.class).getStatusCode().value());
        assertEquals(null, groupLine(token, mover, formation.contextId()));
        Long second = post(token, context + "/formations", "{\"generationId\":" + formation.generationId() + "}",
            GroupFormationView.class).getBody().id();
        assertEquals(200, post(token, context + "/formations/" + second + "/accept", "", String.class)
            .getStatusCode().value());
        assertEquals(second.longValue(), groupLine(token, mover, formation.contextId()).get("formationId").asLong());
    }

    private static List<String> sortedFields(JsonNode node) {
        List<String> names = new java.util.ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names.stream().sorted().toList();
    }

    private JsonNode groupLine(String token, Long studentId, Long contextId) {
        JsonNode groups = restTemplate.exchange("/api/students/" + studentId + "/groups", HttpMethod.GET,
            bearerOnly(token), JsonNode.class).getBody();
        JsonNode found = null;
        for (JsonNode line : groups) {
            if (line.get("contextId").asLong() == contextId) {
                assertEquals(null, found, "one line per context");
                found = line;
            }
        }
        return found;
    }

    @Test
    void aFormationOfAnotherContextOrGenerationIsNotFound() {
        String token = loginTeacher();
        GroupFormationView formation = formation(token);
        Long other = contextWith(token, 4);
        assertEquals(404, restTemplate.exchange("/api/grouping-contexts/" + other + "/formations/" + formation.id(),
            HttpMethod.GET, bearerOnly(token), String.class).getStatusCode().value());
        assertEquals(404, post(token, "/api/grouping-contexts/" + other + "/formations",
            "{\"generationId\":" + formation.generationId() + "}", String.class).getStatusCode().value());
    }
}
