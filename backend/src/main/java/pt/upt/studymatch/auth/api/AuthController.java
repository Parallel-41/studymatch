package pt.upt.studymatch.auth.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.upt.studymatch.auth.application.AuthService;
import pt.upt.studymatch.auth.application.AuthenticationRequiredException;

/**
 * Sign-in, current user and sign-out (ADR-0005). These endpoints check the token themselves, so they work the
 * same whether {@code studymatch.security.enabled} is on or off.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return LoginResponse.from(authService.login(request.email(), request.password()));
    }

    @GetMapping("/me")
    public UserResponse me(HttpServletRequest request) {
        return BearerToken.from(request)
            .flatMap(authService::authenticate)
            .map(UserResponse::from)
            .orElseThrow(AuthenticationRequiredException::new);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        String token = BearerToken.from(request).orElseThrow(AuthenticationRequiredException::new);
        authService.logout(token);
    }
}
