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

/** Editing the catalogue (#175) against MySQL with the real migrations and their foreign keys. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class CompetencyAdminApiIntegrationTest {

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

    private ResponseEntity<JsonNode> send(HttpMethod method, String path, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private long id(String sql) {
        return jdbcTemplate.queryForObject(sql, Long.class);
    }

    @Test
    void competenciesAreCreatedEditedAndDeleted() {
        ResponseEntity<JsonNode> created = send(HttpMethod.POST, "/api/competencies",
            "{\"code\":\"PROG_FP\",\"name\":\"Functional Programming\",\"areaCode\":\"PROG\"}");
        assertEquals(201, created.getStatusCode().value());
        long id = created.getBody().get("id").asLong();
        assertEquals(409, send(HttpMethod.POST, "/api/competencies",
            "{\"code\":\"PROG_FP\",\"name\":\"Again\",\"areaCode\":\"PROG\"}").getStatusCode().value());
        assertEquals(400, send(HttpMethod.POST, "/api/competencies",
            "{\"code\":\"X_1\",\"name\":\"X\",\"areaCode\":\"NOPE\"}").getStatusCode().value());

        assertEquals(200, send(HttpMethod.PUT, "/api/competencies/" + id,
            "{\"code\":\"QUAL_FP\",\"name\":\"Functional testing\",\"areaCode\":\"QUAL\"}").getStatusCode().value());
        JsonNode catalogue = restTemplate.getForObject("/api/competencies", JsonNode.class);
        JsonNode qual = catalogue.get(3);
        assertEquals("QUAL", qual.get("code").asText());
        assertEquals("QUAL_FP", qual.get("competencies").get(qual.get("competencies").size() - 1).get("code").asText());

        assertEquals(204, send(HttpMethod.DELETE, "/api/competencies/" + id, null).getStatusCode().value());
        assertEquals(404, send(HttpMethod.DELETE, "/api/competencies/" + id, null).getStatusCode().value());
    }

    @Test
    void aCompetencyThatCourseUnitsWeighCannotBeDeletedOrRecoded() {
        long dbSql = id("SELECT id FROM competency WHERE code = 'DB_SQL'");

        assertEquals(409, send(HttpMethod.DELETE, "/api/competencies/" + dbSql, null).getStatusCode().value());
        assertEquals(409, send(HttpMethod.PUT, "/api/competencies/" + dbSql,
            "{\"code\":\"DB_SQL2\",\"name\":\"SQL\",\"areaCode\":\"DB\"}").getStatusCode().value());
        assertEquals(200, send(HttpMethod.PUT, "/api/competencies/" + dbSql,
            "{\"code\":\"DB_SQL\",\"name\":\"Relational Databases\",\"areaCode\":\"DB\"}").getStatusCode().value(),
            "the name can change");
    }

    @Test
    void anAreaIsRenamedButKeepsItsCode() {
        long soft = id("SELECT id FROM competency_area WHERE code = 'SOFT'");

        ResponseEntity<JsonNode> renamed = send(HttpMethod.PUT, "/api/competency-areas/" + soft, "{\"name\":\"Soft Skills\"}");

        assertEquals(200, renamed.getStatusCode().value());
        assertEquals("SOFT", renamed.getBody().get("code").asText());
        assertEquals("Soft Skills", renamed.getBody().get("name").asText());
        assertEquals(404, send(HttpMethod.PUT, "/api/competency-areas/999", "{\"name\":\"X\"}").getStatusCode().value());
    }
}
