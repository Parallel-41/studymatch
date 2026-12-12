package pt.upt.studymatch.auth.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import pt.upt.studymatch.auth.application.AuthService;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.domain.Role;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The filter on its own, without Spring: 401 without a valid token, public endpoints untouched, security headers set. */
class AuthFilterTest {

    private static final AuthenticatedUser TEACHER =
        new AuthenticatedUser(2L, "teacher1@upt.pt", "Demo Teacher 1", Role.TEACHER, null);

    private AuthService authService;
    private AuthFilter filter;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        when(authService.authenticate(anyString())).thenReturn(Optional.empty());
        when(authService.authenticate("good")).thenReturn(Optional.of(TEACHER));
        ObjectMapper objectMapper = JsonMapper.builder()
            .findAndAddModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();
        filter = new AuthFilter(authService, objectMapper,
            Clock.fixed(Instant.parse("2026-12-07T10:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void aRequestWithoutTokenGets401InTheApiErrorFormatAndDoesNotReachTheController() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(new MockHttpServletRequest("GET", "/api/students"), response, chain);

        assertEquals(401, response.getStatus());
        assertNull(chain.getRequest(), "the request must not go further");
        assertEquals("Bearer", response.getHeader("WWW-Authenticate"));
        assertSecurityHeaders(response);
        String body = response.getContentAsString();
        assertTrue(body.contains("\"status\":401"));
        assertTrue(body.contains("\"error\":\"Unauthorized\""));
        assertTrue(body.contains("\"message\":\"Sign in to use this endpoint.\""));
        assertTrue(body.contains("\"path\":\"/api/students\""));
        assertTrue(body.contains("\"timestamp\":\"2026-12-07T10:00:00Z\""));
    }

    @ParameterizedTest(name = "Authorization: {0}")
    @CsvSource({"Bearer unknown", "Basic Z29vZA==", "good", "Bearer"})
    void anUnknownTokenOrAnotherSchemeGets401(String header) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/students");
        request.addHeader("Authorization", header);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertSecurityHeaders(response);
    }

    @Test
    void aValidTokenGoesThroughAndTheUserIsKeptForTheRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/students");
        request.addHeader("Authorization", "bearer good");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNotNull(chain.getRequest());
        assertEquals(Optional.of(TEACHER), CurrentUser.from(request));
        assertSecurityHeaders(response);
    }

    @Test
    void aRoleThatMayNotDoItGets403InTheApiErrorFormatAndDoesNotReachTheController() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/students");
        request.addHeader("Authorization", "Bearer good");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest(), "the request must not go further");
        assertNull(response.getHeader("WWW-Authenticate"), "the user is signed in; signing in again does not help");
        assertSecurityHeaders(response);
        String body = response.getContentAsString();
        assertTrue(body.contains("\"status\":403"));
        assertTrue(body.contains("\"error\":\"Forbidden\""));
        assertTrue(body.contains("\"message\":\"Your account cannot do this.\""));
        assertTrue(body.contains("\"path\":\"/api/students\""));
    }

    /** Public endpoints, pre-flight requests and anything outside /api are not checked. */
    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
        "GET, /api/health",
        "POST, /api/auth/login",
        "OPTIONS, /api/students",
        "GET, /index.html"
    })
    void publicRequestsAreNotChecked(String method, String path) throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest(method, path), response, chain);

        assertNotNull(chain.getRequest());
        if (path.startsWith("/api/")) {
            assertSecurityHeaders(response);
        } else {
            assertNull(response.getHeader("X-Content-Type-Options"));
            assertNull(response.getHeader("Cache-Control"));
        }
    }

    @Test
    void onlyTheExactPublicEndpointsAreOpen() {
        assertTrue(AuthFilter.isPublic("GET", "/api/health"));
        assertTrue(AuthFilter.isPublic("POST", "/api/auth/login"));
        assertFalse(AuthFilter.isPublic("GET", "/api/auth/login"));
        assertFalse(AuthFilter.isPublic("POST", "/api/health"));
        assertFalse(AuthFilter.isPublic("GET", "/api/auth/me"));
    }

    private static void assertSecurityHeaders(MockHttpServletResponse response) {
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        assertEquals("no-store", response.getHeader("Cache-Control"));
    }
}
