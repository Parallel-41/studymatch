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
import pt.upt.studymatch.auth.domain.AccessRules;
import pt.upt.studymatch.common.api.ApiError;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Adds security response headers to every {@code /api} response (#250), answers 401 ({@link ApiError})
 * for an {@code /api} request without a valid session token, 403 when the role of the user may not do it
 * ({@link AccessRules}, #173), and otherwise keeps the user for {@link CurrentUser}.
 * Health and sign-in stay public. Registered only when
 * {@code studymatch.security.enabled} is true ({@link SecurityFilterConfig}).
 */
public class AuthFilter extends OncePerRequestFilter {

    static final String FORBIDDEN_MESSAGE = "Your account cannot do this.";
    static final String CONTENT_TYPE_OPTIONS_HEADER = "X-Content-Type-Options";
    static final String CONTENT_TYPE_OPTIONS_VALUE = "nosniff";
    static final String CACHE_CONTROL_HEADER = "Cache-Control";
    static final String CACHE_CONTROL_VALUE = "no-store";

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
        return !pathOf(request).startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        response.setHeader(CONTENT_TYPE_OPTIONS_HEADER, CONTENT_TYPE_OPTIONS_VALUE);
        response.setHeader(CACHE_CONTROL_HEADER, CACHE_CONTROL_VALUE);

        String path = pathOf(request);
        if ("OPTIONS".equals(request.getMethod()) || isPublic(request.getMethod(), path)) {
            chain.doFilter(request, response);
            return;
        }
        Optional<AuthenticatedUser> user = BearerToken.from(request).flatMap(authService::authenticate);
        if (user.isEmpty()) {
            response.setHeader("WWW-Authenticate", "Bearer");
            writeError(request, response, HttpStatus.UNAUTHORIZED, AuthenticationRequiredException.MESSAGE);
            return;
        }
        AuthenticatedUser signedIn = user.get();
        if (!AccessRules.allows(signedIn.role(), signedIn.studentId(), request.getMethod(), path)) {
            writeError(request, response, HttpStatus.FORBIDDEN, FORBIDDEN_MESSAGE);
            return;
        }
        request.setAttribute(CurrentUser.ATTRIBUTE, signedIn);
        chain.doFilter(request, response);
    }

    private void writeError(HttpServletRequest request, HttpServletResponse response, HttpStatus status,
                            String message) throws IOException {
        ApiError error = new ApiError(
            Instant.now(clock),
            status.value(),
            status.getReasonPhrase(),
            message,
            pathOf(request)
        );
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), error);
    }

    private static String pathOf(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
