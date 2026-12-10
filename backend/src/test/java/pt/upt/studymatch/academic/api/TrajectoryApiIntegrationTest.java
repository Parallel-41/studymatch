package pt.upt.studymatch.academic.api;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class TrajectoryApiIntegrationTest {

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

    @BeforeEach
    void signInAsAdmin() {
        AdminSession.signIn(restTemplate);
    }

    private static HttpEntity<String> json(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    private Long createStudent(String suffix) {
        jdbcTemplate.update(
            "INSERT INTO student (number, name, email, registration_year, degree_program_id) " +
            "SELECT ?, ?, ?, 2024, id FROM degree_program WHERE code = 'LEI'",
            "TRJ-" + suffix, "Student " + suffix, "trj-" + suffix + "@example.com"
        );
        return jdbcTemplate.queryForObject("SELECT id FROM student WHERE number = ?", Long.class, "TRJ-" + suffix);
    }

    @Test
    void fullEnrolmentAndAttemptLifecycleUpdatesTrajectoryAndKeepsHistoryCompatible() {
        Long studentId = createStudent("01");

        ResponseEntity<TrajectoryResponse.EnrolmentView> created = restTemplate.postForEntity(
            "/api/students/" + studentId + "/enrolments",
            json("{\"courseUnitCode\":\"PROG1\",\"academicYear\":\"2024/25\"}"),
            TrajectoryResponse.EnrolmentView.class
        );
        assertEquals(201, created.getStatusCode().value());
        Long enrolmentId = created.getBody().id();
        assertEquals("ENROLLED", created.getBody().status());

        // UC-04 3c: duplicate enrolment for same UC and year returns existing one
        ResponseEntity<TrajectoryResponse.EnrolmentView> existing = restTemplate.postForEntity(
            "/api/students/" + studentId + "/enrolments",
            json("{\"courseUnitCode\":\"PROG1\",\"academicYear\":\"2024/25\"}"),
            TrajectoryResponse.EnrolmentView.class
        );
        assertEquals(200, existing.getStatusCode().value());
        assertEquals(enrolmentId, existing.getBody().id());

        // Add failing attempt -> FAILED
        ResponseEntity<TrajectoryResponse.AttemptView> normalAttempt = restTemplate.postForEntity(
            "/api/enrolments/" + enrolmentId + "/attempts",
            json("{\"season\":\"NORMAL\",\"grade\":8,\"date\":\"2025-01-20\"}"),
            TrajectoryResponse.AttemptView.class
        );
        assertEquals(201, normalAttempt.getStatusCode().value());
        Long attemptId = normalAttempt.getBody().id();

        // Duplicate season -> 409 Conflict
        assertEquals(409, restTemplate.postForEntity(
            "/api/enrolments/" + enrolmentId + "/attempts",
            json("{\"season\":\"NORMAL\",\"grade\":11,\"date\":\"2025-01-25\"}"),
            String.class
        ).getStatusCode().value());

        // Future date -> 400 Bad Request (UC-04 3d)
        assertEquals(400, restTemplate.postForEntity(
            "/api/enrolments/" + enrolmentId + "/attempts",
            json("{\"season\":\"RECURSO\",\"grade\":12,\"date\":\"2099-01-01\"}"),
            String.class
        ).getStatusCode().value());

        // MELHORIA rejected while enrolment is FAILED (R4)
        assertEquals(400, restTemplate.postForEntity(
            "/api/enrolments/" + enrolmentId + "/attempts",
            json("{\"season\":\"MELHORIA\",\"grade\":16,\"date\":\"2025-07-10\"}"),
            String.class
        ).getStatusCode().value());

        // Update attempt to passing grade 15 -> PASSED
        ResponseEntity<TrajectoryResponse.AttemptView> updated = restTemplate.exchange(
            "/api/enrolments/" + enrolmentId + "/attempts/" + attemptId,
            HttpMethod.PUT,
            json("{\"season\":\"NORMAL\",\"grade\":15,\"date\":\"2025-01-20\"}"),
            TrajectoryResponse.AttemptView.class
        );
        assertEquals(200, updated.getStatusCode().value());
        assertEquals(15, updated.getBody().grade());

        // Add MELHORIA now that enrolment is PASSED -> updates finalGrade
        assertEquals(201, restTemplate.postForEntity(
            "/api/enrolments/" + enrolmentId + "/attempts",
            json("{\"season\":\"MELHORIA\",\"grade\":17,\"date\":\"2025-07-10\"}"),
            TrajectoryResponse.AttemptView.class
        ).getStatusCode().value());

        // Verify trajectory summary & legacy /history endpoint
        TrajectoryResponse trajectory = restTemplate.getForObject(
            "/api/students/" + studentId + "/trajectory", TrajectoryResponse.class
        );
        assertEquals(6, trajectory.summary().completedEcts());
        assertEquals(17.0, trajectory.summary().weightedAverage());
        assertEquals(1, trajectory.summary().passedUnits());
        assertEquals(0, trajectory.summary().inProgressUnits());

        HistoryResponse history = restTemplate.getForObject(
            "/api/students/" + studentId + "/history", HistoryResponse.class
        );
        assertEquals(17, history.years().get(0).semesters().get(0).units().get(0).bestGrade());

        // Delete attempt -> 204
        assertEquals(204, restTemplate.exchange(
            "/api/enrolments/" + enrolmentId + "/attempts/" + attemptId,
            HttpMethod.DELETE, null, Void.class
        ).getStatusCode().value());

        // Withdraw enrolment -> WITHDRAWN and cleared from evidence
        ResponseEntity<TrajectoryResponse.EnrolmentView> withdrawn = restTemplate.postForEntity(
            "/api/enrolments/" + enrolmentId + "/withdraw", null, TrajectoryResponse.EnrolmentView.class
        );
        assertEquals(200, withdrawn.getStatusCode().value());
        assertEquals("WITHDRAWN", withdrawn.getBody().status());
        assertNotNull(withdrawn.getBody().withdrawnAt());
        assertNull(withdrawn.getBody().finalGrade());

        TrajectoryResponse afterWithdraw = restTemplate.getForObject(
            "/api/students/" + studentId + "/trajectory", TrajectoryResponse.class
        );
        assertEquals(0, afterWithdraw.summary().completedEcts());
        assertNull(afterWithdraw.summary().weightedAverage());

        // Delete enrolment -> 204 and empty trajectory
        assertEquals(204, restTemplate.exchange(
            "/api/enrolments/" + enrolmentId, HttpMethod.DELETE, null, Void.class
        ).getStatusCode().value());
        assertTrue(restTemplate.getForObject("/api/students/" + studentId + "/trajectory", TrajectoryResponse.class)
            .years().isEmpty());
    }

    @Test
    void returns400And404ApiErrorsForInvalidInputsAndMissingResources() {
        Long studentId = createStudent("02");
        assertEquals(400, restTemplate.postForEntity(
            "/api/students/" + studentId + "/enrolments",
            json("{\"courseUnitCode\":\"UNKNOWN\",\"academicYear\":\"2024/25\"}"),
            String.class
        ).getStatusCode().value());
        assertEquals(400, restTemplate.postForEntity(
            "/api/students/" + studentId + "/enrolments",
            json("{\"courseUnitCode\":\"PROG1\",\"academicYear\":\"2024/26\"}"),
            String.class
        ).getStatusCode().value());
        assertEquals(404, restTemplate.getForEntity("/api/students/999999/trajectory", String.class)
            .getStatusCode().value());
        assertEquals(404, restTemplate.postForEntity("/api/enrolments/999999/withdraw", null, String.class)
            .getStatusCode().value());
        assertEquals(404, restTemplate.exchange("/api/enrolments/999999/attempts/999999", HttpMethod.DELETE, null, String.class)
            .getStatusCode().value());
    }
}
