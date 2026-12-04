package pt.upt.studymatch.auth.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import pt.upt.studymatch.auth.application.AuthService;

import java.time.Clock;

/** The switch of ADR-0005: without {@code studymatch.security.enabled=true} the API stays open. */
@Configuration
@ConditionalOnProperty(prefix = "studymatch.security", name = "enabled", havingValue = "true")
public class SecurityFilterConfig {

    @Bean
    public FilterRegistrationBean<AuthFilter> authFilterRegistration(
        AuthService authService,
        ObjectMapper objectMapper,
        Clock clock
    ) {
        FilterRegistrationBean<AuthFilter> registration =
            new FilterRegistrationBean<>(new AuthFilter(authService, objectMapper, clock));
        registration.setName("authFilter");
        registration.addUrlPatterns("/api/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}
