package pt.upt.studymatch.auth.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * The whole sign-in flow against MySQL with the real migrations (V13 demo accounts), with the filter switched on
 * by the "security" test profile. The rest of the test suite runs with it off, as the application does in #172.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("security")
@Testcontainers(disabledWithoutDocker = true)
class AuthApiIntegrationTest {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("studymatch_test")
        .withUsername("studymatch")
        .withPassword("studymatch-test-password");

    @Autowired
    private TestRestTemplate restTemplate;

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Test
    void healthAndLoginArePublicAndEveryOtherEndpointNeedsAToken() {
        assertEquals(200, restTemplate.getForEntity("/api/health", String.class).getStatusCode().value());

        ResponseEntity<JsonNode> withoutToken = restTemplate.getForEntity("/api/students", JsonNode.class);
        assertEquals(401, withoutToken.getStatusCode().value());
        assertEquals("Unauthorized", withoutToken.getBody().get("error").asText());
        assertEquals("/api/students", withoutToken.getBody().get("path").asText());

        String token = login("teacher1@upt.pt", "studymatch").get("token").asText();
        assertEquals(200, get("/api/students", token).getStatusCode().value());
        assertEquals(401, get("/api/students", "not-a-token").getStatusCode().value());
    }

    @Test
    void aStudentSignsInWithTheirEmailAndIsLinkedToTheirStudentRecord() {
        JsonNode body = login("V10.S01@upt.pt", "studymatch");

        JsonNode user = body.get("user");
        assertEquals("v10.s01@upt.pt", user.get("email").asText());
        assertEquals("Beatriz Almeida", user.get("name").asText());
        assertEquals("STUDENT", user.get("role").asText());
        assertFalse(user.get("studentId").isNull());
        assertNotNull(body.get("expiresAt").asText());
    }

    @Test
    void meReturnsTheSignedInUserAndLogoutEndsTheSession() {
        String token = login("admin@upt.pt", "studymatch").get("token").asText();

        ResponseEntity<JsonNode> me = get("/api/auth/me", token);
        assertEquals(200, me.getStatusCode().value());
        assertEquals("ADMIN", me.getBody().get("role").asText());
        assertEquals("Demo Admin", me.getBody().get("name").asText());

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        ResponseEntity<Void> logout = restTemplate.exchange(
            "/api/auth/logout", HttpMethod.POST, new HttpEntity<>(headers), Void.class);
        assertEquals(204, logout.getStatusCode().value());

        assertEquals(401, get("/api/auth/me", token).getStatusCode().value());
        assertEquals(401, get("/api/students", token).getStatusCode().value());
    }

    @Test
    void aWrongPasswordGives401WithoutSayingWhetherTheEmailExists() {
        ResponseEntity<JsonNode> wrongPassword = restTemplate.postForEntity(
            "/api/auth/login", Map.of("email", "teacher2@upt.pt", "password", "wrong"), JsonNode.class);
        ResponseEntity<JsonNode> unknownEmail = restTemplate.postForEntity(
            "/api/auth/login", Map.of("email", "nobody@upt.pt", "password", "wrong"), JsonNode.class);

        assertEquals(401, wrongPassword.getStatusCode().value());
        assertEquals(401, unknownEmail.getStatusCode().value());
        assertEquals(wrongPassword.getBody().get("message"), unknownEmail.getBody().get("message"));
    }

    private JsonNode login(String email, String password) {
        ResponseEntity<JsonNode> response = restTemplate.postForEntity(
            "/api/auth/login", Map.of("email", email, "password", password), JsonNode.class);
        assertEquals(200, response.getStatusCode().value(), "sign-in of " + email);
        return response.getBody();
    }

    private ResponseEntity<JsonNode> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
    }
}
