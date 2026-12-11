package pt.upt.studymatch.grouping.api;

import org.junit.jupiter.api.Test;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.domain.Role;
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
import pt.upt.studymatch.auth.api.LoginResponse;
import pt.upt.studymatch.grouping.application.GroupingContextService;
import pt.upt.studymatch.grouping.domain.GroupingContextStatus;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** End-to-end tests for V16 owner isolation, lifecycle transitions and eligible-students (#174). */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "studymatch.security.enabled=true"
)
@Testcontainers(disabledWithoutDocker = true)
class GroupingContextLifecycleApiIntegrationTest {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("studymatch_test")
        .withUsername("studymatch")
        .withPassword("studymatch-test-password");

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private GroupingContextService contextService;

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    private String loginToken(String email) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        LoginResponse login = restTemplate.postForObject(
            "/api/auth/login",
            new HttpEntity<>("{\"email\":\"" + email + "\",\"password\":\"studymatch\"}", headers),
            LoginResponse.class
        );
        assertNotNull(login);
        return login.token();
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
    void teachersSeeOnlyTheirOwnDemoAndCreatedContextsWhileAdminSeesAll() {
        String teacher1 = loginToken("teacher1@upt.pt");
        Long teacher1Id = jdbcTemplate.queryForObject(
            "SELECT id FROM user_account WHERE email = 'teacher1@upt.pt'", Long.class
        );
        AuthenticatedUser teacher1Actor =
            new AuthenticatedUser(teacher1Id, "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null);
        String teacher2 = loginToken("teacher2@upt.pt");
        String admin = loginToken("admin@upt.pt");

        GroupingContextResponse[] t1List = restTemplate.exchange(
            "/api/grouping-contexts",
            HttpMethod.GET,
            bearerOnly(teacher1),
            GroupingContextResponse[].class
        ).getBody();
        assertNotNull(t1List);
        assertTrue(Arrays.stream(t1List).anyMatch(c -> "Software Quality Final Project (LEI)".equals(c.name())));
        assertTrue(Arrays.stream(t1List).noneMatch(c -> "Web Development Team Project (LEI)".equals(c.name())));

        GroupingContextResponse[] t2List = restTemplate.exchange(
            "/api/grouping-contexts",
            HttpMethod.GET,
            bearerOnly(teacher2),
            GroupingContextResponse[].class
        ).getBody();
        assertNotNull(t2List);
        assertEquals(1, t2List.length);
        assertEquals("Web Development Team Project (LEI)", t2List[0].name());
        Long teacher2ContextId = t2List[0].id();

        assertEquals(403, restTemplate.exchange(
            "/api/grouping-contexts/" + teacher2ContextId,
            HttpMethod.GET,
            bearerOnly(teacher1),
            String.class
        ).getStatusCode().value());

        assertEquals(403, restTemplate.exchange(
            "/api/grouping-contexts/" + teacher2ContextId + "/ready",
            HttpMethod.POST,
            bearerOnly(teacher1),
            String.class
        ).getStatusCode().value());

        GroupingContextResponse[] adminList = restTemplate.exchange(
            "/api/grouping-contexts",
            HttpMethod.GET,
            bearerOnly(admin),
            GroupingContextResponse[].class
        ).getBody();
        assertNotNull(adminList);
        assertTrue(adminList.length >= 2);
    }

    @Test
    void enforcesLifecycleStateTransitionsAndReturnsEligibleStudents() {
        String teacher1 = loginToken("teacher1@upt.pt");
        Long qualId = jdbcTemplate.queryForObject("SELECT id FROM course_unit WHERE code = 'QUAL1'", Long.class);

        ResponseEntity<GroupingContextResponse> created = restTemplate.exchange(
            "/api/grouping-contexts",
            HttpMethod.POST,
            bearerJson(teacher1, "{\"name\":\"Lifecycle Test\",\"description\":\"#174\",\"courseUnitId\":" + qualId + "}"),
            GroupingContextResponse.class
        );
        assertEquals(201, created.getStatusCode().value());
        assertNotNull(created.getBody());
        assertEquals(GroupingContextStatus.DRAFT, created.getBody().status());
        Long contextId = created.getBody().id();

        EligibleStudentResponse[] eligible = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/eligible-students",
            HttpMethod.GET,
            bearerOnly(teacher1),
            EligibleStudentResponse[].class
        ).getBody();
        assertNotNull(eligible);
        assertTrue(eligible.length >= 4);

        List<Long> fourStudents = Arrays.stream(eligible).limit(4).map(EligibleStudentResponse::id).toList();
        String participantsJson = "{\"studentIds\":" + fourStudents + "}";

        assertEquals(200, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/participants",
            HttpMethod.PUT,
            bearerJson(teacher1, participantsJson),
            GroupingContextResponse.class
        ).getStatusCode().value());

        ResponseEntity<GroupingContextResponse> ready = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/ready",
            HttpMethod.POST,
            bearerOnly(teacher1),
            GroupingContextResponse.class
        );
        assertEquals(200, ready.getStatusCode().value());
        assertEquals(GroupingContextStatus.READY, ready.getBody().status());

        assertEquals(409, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/participants",
            HttpMethod.PUT,
            bearerJson(teacher1, participantsJson),
            String.class
        ).getStatusCode().value());

        assertEquals(409, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/constraints",
            HttpMethod.POST,
            bearerJson(teacher1, "{\"type\":\"TOGETHER\",\"studentIds\":[" + fourStudents.get(0) + "," + fourStudents.get(1) + "]}"),
            String.class
        ).getStatusCode().value());

        ResponseEntity<GroupingContextResponse> reopened = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/reopen",
            HttpMethod.POST,
            bearerOnly(teacher1),
            GroupingContextResponse.class
        );
        assertEquals(200, reopened.getStatusCode().value());
        assertEquals(GroupingContextStatus.DRAFT, reopened.getBody().status());

        restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/ready",
            HttpMethod.POST,
            bearerOnly(teacher1),
            GroupingContextResponse.class
        );

        contextService.publish(contextId, new AuthenticatedUser(jdbcTemplate.queryForObject("SELECT id FROM user_account WHERE email = 'teacher1@upt.pt'", Long.class), "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null));

        assertEquals(409, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/generations",
            HttpMethod.POST,
            bearerJson(teacher1, "{}"),
            String.class
        ).getStatusCode().value());

        ResponseEntity<GroupingContextResponse> unpublished = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/unpublish",
            HttpMethod.POST,
            bearerOnly(teacher1),
            GroupingContextResponse.class
        );
        assertEquals(200, unpublished.getStatusCode().value());
        assertEquals(GroupingContextStatus.READY, unpublished.getBody().status());

        contextService.publish(contextId, new AuthenticatedUser(jdbcTemplate.queryForObject("SELECT id FROM user_account WHERE email = 'teacher1@upt.pt'", Long.class), "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null));

        ResponseEntity<GroupingContextResponse> closed = restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/close",
            HttpMethod.POST,
            bearerOnly(teacher1),
            GroupingContextResponse.class
        );
        assertEquals(200, closed.getStatusCode().value());
        assertEquals(GroupingContextStatus.CLOSED, closed.getBody().status());

        assertEquals(409, restTemplate.exchange(
            "/api/grouping-contexts/" + contextId + "/reopen",
            HttpMethod.POST,
            bearerOnly(teacher1),
            String.class
        ).getStatusCode().value());
    }
}
