package pt.upt.studymatch.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** BCrypt only reads the first 72 bytes of a password, so longer ones are refused. */
public record LoginRequest(
    @NotBlank @Size(max = 255) String email,
    @NotBlank @Size(max = 72) String password
) {
}
