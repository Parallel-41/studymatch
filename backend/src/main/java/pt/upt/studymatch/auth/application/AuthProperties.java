package pt.upt.studymatch.auth.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * {@code studymatch.security.*} (ADR-0005).
 *
 * @param enabled         when true, every {@code /api} request except health and sign-in needs a valid token.
 *                        Off until #173 turns it on together with the Postman collection and the JMeter plan.
 * @param sessionDuration how long a session token is valid
 */
@ConfigurationProperties(prefix = "studymatch.security")
public record AuthProperties(
    @DefaultValue("false") boolean enabled,
    @DefaultValue("8h") Duration sessionDuration
) {

    public AuthProperties {
        if (sessionDuration == null || sessionDuration.isNegative() || sessionDuration.isZero()) {
            throw new IllegalArgumentException("studymatch.security.session-duration must be positive");
        }
    }
}
