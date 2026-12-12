package pt.upt.studymatch.imports.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import pt.upt.studymatch.auth.api.AdminSession;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** The import of students over HTTP and on MySQL (#179), with the abuse tests of the security assessment (#185). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class StudentImportApiIntegrationTest {

    private static final String PREVIEW = "/api/imports/students/preview";
    private static final String IMPORT = "/api/imports/students";
    private static final String HEADER = "number,name,email,registrationYear,degreeProgramCode\n";
    private static final int ONE_MB = 1024 * 1024;

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("studymatch_test")
        .withUsername("studymatch")
        .withPassword("studymatch-test-password");

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private int studentsBefore;

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @BeforeEach
    void signIn() {
        AdminSession.signIn(restTemplate);
        studentsBefore = students();
    }

    private int students() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM student", Integer.class);
    }

    private static String rows(String prefix, int count) {
        StringBuilder text = new StringBuilder(HEADER);
        for (int i = 1; i <= count; i++) {
            text.append(prefix).append(i).append(",João ").append(i).append(',')
                .append(prefix).append(i).append("@upt.pt,2025,LEI\n");
        }
        return text.toString();
    }

    private ResponseEntity<JsonNode> send(String path, byte[] content, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return "students.csv";
            }
        });
        return restTemplate.exchange(path, HttpMethod.POST, new HttpEntity<>(form, headers), JsonNode.class);
    }

    private ResponseEntity<JsonNode> send(String path, String content) {
        return send(path, content.getBytes(StandardCharsets.UTF_8), null);
    }

    private static void assertBadRequest(ResponseEntity<JsonNode> response, String code) {
        assertEquals(400, response.getStatusCode().value());
        assertEquals(code, response.getBody().get("errors").get(0).get("code").asText());
    }

    @Test
    void thePreviewSavesNothing() {
        ResponseEntity<JsonNode> response = send(PREVIEW, rows("pv", 3));

        assertEquals(200, response.getStatusCode().value());
        assertEquals(3, response.getBody().get("rows").asInt());
        assertEquals(3, response.getBody().get("valid").asInt());
        assertEquals(0, response.getBody().get("errors").size());
        assertEquals(studentsBefore, students());
    }

    @Test
    void theImportSavesEveryStudentAndCannotBeRepeated() {
        ResponseEntity<JsonNode> response = send(IMPORT, rows("im", 3));

        assertEquals(201, response.getStatusCode().value());
        assertEquals(3, response.getBody().get("created").asInt());
        assertEquals(studentsBefore + 3, students());
        assertEquals("João 2", jdbcTemplate.queryForObject(
            "SELECT name FROM student WHERE number = 'im2'", String.class));

        // every imported student has an account, and the password shown once signs them in (#239)
        JsonNode passwords = response.getBody().get("initialPasswords");
        assertEquals(3, passwords.size());
        assertEquals(3, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM user_account u JOIN student s "
            + "ON u.student_id = s.id WHERE s.number IN ('im1', 'im2', 'im3') AND u.role = 'STUDENT'", Integer.class));
        JsonNode first = passwords.get(0);
        HttpHeaders json = new HttpHeaders();
        json.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<JsonNode> login = restTemplate.exchange("/api/auth/login", HttpMethod.POST, new HttpEntity<>(
            "{\"email\":\"" + first.get("email").asText() + "\",\"password\":\""
                + first.get("initialPassword").asText() + "\"}", json), JsonNode.class);
        assertEquals(200, login.getStatusCode().value());

        ResponseEntity<JsonNode> again = send(IMPORT, rows("IM", 3));
        assertBadRequest(again, "ALREADY_EXISTS");
        assertEquals(6, again.getBody().get("errors").size(), "the number and the e-mail of every row");
        assertEquals(studentsBefore + 3, students());
    }

    @Test
    void oneRowWithAnErrorAndNoStudentIsSaved() {
        ResponseEntity<JsonNode> response = send(IMPORT, rows("er", 2) + "er3,Ana,not-an-email,2025,LEI\n");

        assertBadRequest(response, "INVALID");
        assertEquals(4, response.getBody().get("errors").get(0).get("line").asInt());
        assertEquals(studentsBefore, students());
    }

    /** MySQL also ignores accents, so the second e-mail is only refused while saving: the first goes back too. */
    @Test
    void aFailureWhileSavingUndoesTheWholeImport() {
        ResponseEntity<JsonNode> response = send(IMPORT, HEADER
            + "tx1,José,jose.tx@upt.pt,2025,LEI\n"
            + "tx2,José,josé.tx@upt.pt,2025,LEI\n");

        assertEquals(409, response.getStatusCode().value());
        assertEquals(studentsBefore, students());
    }

    @Test
    void acceptsTheMaximumOf1000Students() {
        ResponseEntity<JsonNode> response = send(IMPORT, rows("mx", 1000));

        assertEquals(201, response.getStatusCode().value());
        assertEquals(studentsBefore + 1000, students());
        jdbcTemplate.update("DELETE u FROM user_account u JOIN student s ON u.student_id = s.id WHERE s.number LIKE 'mx%'");
        jdbcTemplate.update("DELETE FROM student WHERE number LIKE 'mx%'");
    }

    @Test
    void refuses1001Students() {
        assertBadRequest(send(IMPORT, rows("mx", 1001)), "TOO_MANY_ROWS");
        assertEquals(studentsBefore, students());
    }

    /** Exactly 1 MB is read (and the name that fills it is too long); one byte more is not. */
    @Test
    void theFileMayHaveUpTo1Mb() {
        byte[] file = new byte[ONE_MB];
        Arrays.fill(file, (byte) 'x');
        byte[] start = (HEADER + "a1,").getBytes(StandardCharsets.UTF_8);
        byte[] end = ",a1@upt.pt,2025,LEI".getBytes(StandardCharsets.UTF_8);
        System.arraycopy(start, 0, file, 0, start.length);
        System.arraycopy(end, 0, file, file.length - end.length, end.length);

        ResponseEntity<JsonNode> response = send(PREVIEW, file, null);

        assertEquals(200, response.getStatusCode().value());
        assertEquals("name", response.getBody().get("errors").get(0).get("field").asText());
    }

    @ParameterizedTest(name = "{0} bytes")
    @ValueSource(ints = {ONE_MB + 1, 5 * ONE_MB, 12 * ONE_MB})
    void aLargerFileIsRefused(int size) {
        ResponseEntity<JsonNode> response = send(IMPORT, new byte[size], null);

        assertEquals(400, response.getStatusCode().value());
        assertEquals("The file must not be larger than 1 MB.", response.getBody().get("message").asText());
        assertEquals(IMPORT, response.getBody().get("path").asText());
    }

    @Test
    void filesThatAreNotStudentsAreRefused() {
        assertBadRequest(send(IMPORT, ""), "EMPTY_FILE");
        assertBadRequest(send(IMPORT, "name,number\nAna,a1\n"), "HEADER");
        assertBadRequest(send(IMPORT, new byte[]{(byte) 0x89, 'P', 'N', 'G', 0, (byte) 0xFF}, null), "NOT_UTF8");
        assertEquals(studentsBefore, students());
    }

    @Test
    void aBrokenFormIsRefused() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.CONTENT_TYPE, "multipart/form-data");

        ResponseEntity<JsonNode> response = restTemplate.exchange(IMPORT, HttpMethod.POST,
            new HttpEntity<>("no boundary", headers), JsonNode.class);

        assertEquals(400, response.getStatusCode().value());
    }

    @ParameterizedTest
    @ValueSource(strings = {"=HYPERLINK(1)", "+1", "-1", "@SUM(1)"})
    void formulasAreRefused(String name) {
        assertBadRequest(send(IMPORT, HEADER + "fx1," + name + ",fx1@upt.pt,2025,LEI\n"), "FORMULA");
        assertEquals(studentsBefore, students());
    }

    @ParameterizedTest
    @ValueSource(strings = {"teacher1@upt.pt", "v10.s01@upt.pt"})
    void onlyTheAdminMayImport(String email) {
        JsonNode login = restTemplate.postForObject("/api/auth/login",
            Map.of("email", email, "password", "studymatch"), JsonNode.class);
        assertNotNull(login.get("token"));
        byte[] file = rows("no", 1).getBytes(StandardCharsets.UTF_8);

        for (String path : new String[]{PREVIEW, IMPORT}) {
            ResponseEntity<JsonNode> response = send(path, file, login.get("token").asText());
            assertEquals(403, response.getStatusCode().value(), path);
            assertEquals("Your account cannot do this.", response.getBody().get("message").asText());
        }
        assertEquals(studentsBefore, students());
    }
}
