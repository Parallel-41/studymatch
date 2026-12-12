package pt.upt.studymatch.profile.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import pt.upt.studymatch.auth.api.AdminSession;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class QuizApiIntegrationTest {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("studymatch_test")
        .withUsername("studymatch")
        .withPassword("studymatch-test-password");

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void signIn() {
        AdminSession.signIn(restTemplate);
    }

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Test
    void studentAttemptsUseTheBestScoreAndDoNotReplaceTheirSelfAssessment() {
        long studentId = jdbc.queryForObject(
            "SELECT id FROM student WHERE number = 'V10-S23'", Long.class);
        String studentEmail = jdbc.queryForObject(
            "SELECT email FROM user_account WHERE student_id = ?", String.class, studentId);
        String token = restTemplate.postForObject("/api/auth/login",
            Map.of("email", studentEmail, "password", "studymatch"), JsonNode.class).path("token").asText();
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM quiz q WHERE (SELECT COUNT(*) FROM quiz_question qq WHERE qq.quiz_id = q.id) < 3",
            Integer.class)).isZero();

        JsonNode selfAssessment = get("/api/students/" + studentId + "/self-assessment", token).getBody();
        assertThat(selfAssessment.path("levels").path("PROG").asDouble()).isEqualTo(65.0);

        Map<Long, Long> correctAnswers = answers(1L, true);
        ResponseEntity<JsonNode> firstAttempt = submit(studentId, token, 1L, correctAnswers);
        assertThat(firstAttempt.getStatusCode().value()).isEqualTo(201);
        assertThat(firstAttempt.getBody().path("score").asDouble()).isEqualTo(100.0);

        JsonNode quizScores = get("/api/students/" + studentId + "/quiz-scores", token).getBody();
        assertThat(quizScores).hasSize(1);
        assertThat(quizScores.get(0).path("score").asDouble()).isEqualTo(100.0);

        JsonNode profile = get("/api/students/" + studentId + "/profile", token).getBody();
        assertThat(areaLevel(profile, "PROG")).isEqualTo(86.0);

        ResponseEntity<JsonNode> retake = submit(studentId, token, 1L, answers(1L, false));
        assertThat(retake.getBody().path("score").asDouble()).isZero();
        JsonNode scoresAfterRetake = get("/api/students/" + studentId + "/quiz-scores", token).getBody();
        assertThat(scoresAfterRetake).hasSize(2);
        assertThat(scoresAfterRetake.findValuesAsText("score")).contains("100.0", "0.0");
        assertThat(areaLevel(get("/api/students/" + studentId + "/profile", token).getBody(), "PROG"))
            .isEqualTo(86.0);
        assertThat(get("/api/students/" + studentId + "/self-assessment", token)
            .getBody().path("levels").path("PROG").asDouble()).isEqualTo(65.0);
    }

    @Test
    void unknownQuizAndStudentReturnNotFound() {
        ResponseEntity<JsonNode> unknownQuiz = restTemplate.getForEntity("/api/quizzes/999999", JsonNode.class);
        assertThat(unknownQuiz.getStatusCode().value()).isEqualTo(404);

        ResponseEntity<JsonNode> unknownStudent =
            restTemplate.getForEntity("/api/students/999999/quiz-scores", JsonNode.class);
        assertThat(unknownStudent.getStatusCode().value()).isEqualTo(404);
    }

    private Map<Long, Long> answers(long quizId, boolean correct) {
        String sql = "SELECT qq.id, qo.id FROM quiz_question qq JOIN quiz_option qo ON qo.question_id = qq.id "
            + "WHERE qq.quiz_id = ? AND qo.is_correct = ? ORDER BY qq.position, qo.position";
        List<Map.Entry<Long, Long>> rows = jdbc.query(sql, (result, row) ->
            Map.entry(result.getLong(1), result.getLong(2)), quizId, correct);
        Map<Long, Long> answers = new LinkedHashMap<>();
        rows.forEach(answer -> answers.putIfAbsent(answer.getKey(), answer.getValue()));
        return answers;
    }

    private ResponseEntity<JsonNode> submit(long studentId, String token, long quizId, Map<Long, Long> answers) {
        return restTemplate.exchange("/api/students/" + studentId + "/quiz-attempts", HttpMethod.POST,
            new HttpEntity<>(Map.of("quizId", quizId, "answers", answers), headers(token)), JsonNode.class);
    }

    private ResponseEntity<JsonNode> get(String path, String token) {
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers(token)), JsonNode.class);
    }

    private static HttpHeaders headers(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private static double areaLevel(JsonNode profile, String areaCode) {
        for (JsonNode area : profile.path("areas")) {
            if (areaCode.equals(area.path("code").asText())) return area.path("level").asDouble();
        }
        throw new AssertionError("Profile did not contain area " + areaCode);
    }
}
