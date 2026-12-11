package pt.upt.studymatch.auth.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Signs the demo admin (V13) in and sends its token on every request of the test's {@link TestRestTemplate}, now
 * that the API needs one (#173). A request that sets its own {@code Authorization} header keeps it.
 */
public final class AdminSession {

    private AdminSession() {
    }

    public static void signIn(TestRestTemplate restTemplate) {
        List<ClientHttpRequestInterceptor> interceptors = restTemplate.getRestTemplate().getInterceptors();
        if (interceptors.stream().anyMatch(BearerToken.class::isInstance)) {
            return;
        }
        JsonNode login = restTemplate.postForObject(
            "/api/auth/login", Map.of("email", "admin@upt.pt", "password", "studymatch"), JsonNode.class);
        interceptors.add(new BearerToken(login.get("token").asText()));
    }

    private record BearerToken(String token) implements ClientHttpRequestInterceptor {
        @Override
        public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
            if (!request.getHeaders().containsKey(HttpHeaders.AUTHORIZATION)) {
                request.getHeaders().setBearerAuth(token);
            }
            return execution.execute(request, body);
        }
    }
}
