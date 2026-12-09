package pt.upt.studymatch.auth.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import pt.upt.studymatch.auth.application.AuthService;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.application.AuthenticationRequiredException;
import pt.upt.studymatch.common.api.ApiError;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Answers 401 ({@link ApiError}) for an {@code /api} request without a valid session token, and otherwise keeps
 * the user for {@link CurrentUser}. Health and sign-in stay public. Registered only when
 * {@code studymatch.security.enabled} is true ({@link SecurityFilterConfig}).
 */
public class AuthFilter extends OncePerRequestFilter {

    private final AuthService authService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public AuthFilter(AuthService authService, ObjectMapper objectMapper, Clock clock) {
        this.authService = authService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    static boolean isPublic(String method, String path) {
        return ("GET".equals(method) && "/api/health".equals(path))
            || ("POST".equals(method) && "/api/auth/login".equals(path));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = pathOf(request);
        return !path.startsWith("/api/")
            || "OPTIONS".equals(request.getMethod())
            || isPublic(request.getMethod(), path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        Optional<AuthenticatedUser> user = BearerToken.from(request).flatMap(authService::authenticate);
        if (user.isEmpty()) {
            writeUnauthorized(request, response);
            return;
        }
        request.setAttribute(CurrentUser.ATTRIBUTE, user.get());
        chain.doFilter(request, response);
    }

    private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpStatus status = HttpStatus.UNAUTHORIZED;
        ApiError error = new ApiError(
            Instant.now(clock),
            status.value(),
            status.getReasonPhrase(),
            AuthenticationRequiredException.MESSAGE,
            pathOf(request)
        );
        response.setStatus(status.value());
        response.setHeader("WWW-Authenticate", "Bearer");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), error);
    }

    private static String pathOf(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
