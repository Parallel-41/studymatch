package pt.upt.studymatch.auth.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.upt.studymatch.auth.application.AccountLockedException;
import pt.upt.studymatch.auth.application.AuthService;
import pt.upt.studymatch.auth.application.AuthenticatedUser;
import pt.upt.studymatch.auth.application.InvalidCredentialsException;
import pt.upt.studymatch.auth.application.LoginResult;
import pt.upt.studymatch.auth.domain.Role;
import pt.upt.studymatch.common.api.GlobalExceptionHandler;
import pt.upt.studymatch.common.config.ClockConfig;

import java.time.Instant;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class)
@Import({GlobalExceptionHandler.class, ClockConfig.class})
class AuthControllerTest {

    private static final AuthenticatedUser STUDENT =
        new AuthenticatedUser(10L, "v10.s01@upt.pt", "Beatriz Almeida", Role.STUDENT, 7L);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @Test
    void loginReturnsTheTokenItsExpiryAndTheUser() throws Exception {
        when(authService.login("v10.s01@upt.pt", "studymatch"))
            .thenReturn(new LoginResult("the-token", Instant.parse("2026-12-07T18:00:00Z"), STUDENT));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"v10.s01@upt.pt\",\"password\":\"studymatch\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").value("the-token"))
            .andExpect(jsonPath("$.expiresAt").value("2026-12-07T18:00:00Z"))
            .andExpect(jsonPath("$.user.email").value("v10.s01@upt.pt"))
            .andExpect(jsonPath("$.user.name").value("Beatriz Almeida"))
            .andExpect(jsonPath("$.user.role").value("STUDENT"))
            .andExpect(jsonPath("$.user.studentId").value(7))
            .andExpect(jsonPath("$.user.accountId").doesNotExist());
    }

    @Test
    void wrongCredentialsGive401WithApiError() throws Exception {
        when(authService.login(anyString(), anyString())).thenThrow(new InvalidCredentialsException());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@upt.pt\",\"password\":\"wrong\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.message").value("Wrong e-mail or password."))
            .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }

    @Test
    void aLockedAccountGives429() throws Exception {
        when(authService.login(anyString(), anyString())).thenThrow(new AccountLockedException());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"a@upt.pt\",\"password\":\"wrong\"}"))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.message").value("Too many failed sign-in attempts. Try again in 5 minutes."));
    }

    @Test
    void blankFieldsGive400AndAreNotChecked() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\" \",\"password\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(authService);
    }

    @Test
    void meReturnsTheUserOfTheToken() throws Exception {
        when(authService.authenticate("the-token")).thenReturn(Optional.of(STUDENT));

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer the-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("v10.s01@upt.pt"))
            .andExpect(jsonPath("$.role").value("STUDENT"));
    }

    @Test
    void meWithoutAValidTokenGives401() throws Exception {
        when(authService.authenticate(anyString())).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Sign in to use this endpoint."));
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer expired"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEndsTheSessionOfTheToken() throws Exception {
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer the-token"))
            .andExpect(status().isNoContent());

        verify(authService).logout("the-token");
    }

    @Test
    void logoutWithoutATokenGives401() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
            .andExpect(status().isUnauthorized());

        verifyNoInteractions(authService);
    }
}
