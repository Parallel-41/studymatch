package pt.upt.studymatch.competency.api;

import com.fasterxml.jackson.databind.JsonNode;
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

/** Weights per course unit (#175) against MySQL with the real migrations. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class CourseUnitWeightApiIntegrationTest {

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

    private ResponseEntity<JsonNode> put(String path, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(path, HttpMethod.PUT, new HttpEntity<>(body, headers), JsonNode.class);
    }

    @Test
    void weightsAreReadReplacedAndValidated() {
        long db1 = jdbcTemplate.queryForObject("SELECT id FROM course_unit WHERE code = 'DB1'", Long.class);
        String path = "/api/course-units/" + db1 + "/competencies";

        JsonNode seeded = restTemplate.getForObject(path, JsonNode.class);
        assertEquals("DB_SQL", seeded.get(0).get("competencyCode").asText(), "seeded weights, catalogue order");

        ResponseEntity<JsonNode> replaced = put(path,
            "{\"weights\":[{\"competencyCode\":\"DB_MODEL\",\"weight\":1.0},{\"competencyCode\":\"QUAL_TEST\",\"weight\":0.3}]}");
        assertEquals(200, replaced.getStatusCode().value());
        JsonNode read = restTemplate.getForObject(path, JsonNode.class);
        assertEquals(2, read.size());
        assertEquals("DB_MODEL", read.get(0).get("competencyCode").asText());
        assertEquals("QUAL", read.get(1).get("areaCode").asText());
        assertEquals(0.3, read.get(1).get("weight").asDouble());

        assertEquals(400, put(path, "{\"weights\":[{\"competencyCode\":\"DB_SQL\",\"weight\":0}]}").getStatusCode().value());
        assertEquals(400, put(path, "{\"weights\":[{\"competencyCode\":\"NOPE\",\"weight\":0.5}]}").getStatusCode().value());
        assertEquals(2, restTemplate.getForObject(path, JsonNode.class).size(), "a refused request changes nothing");

        assertEquals(200, put(path, "{\"weights\":[]}").getStatusCode().value());
        assertEquals(0, restTemplate.getForObject(path, JsonNode.class).size());
        assertEquals(404, put("/api/course-units/999999/competencies", "{\"weights\":[]}").getStatusCode().value());
    }
}
