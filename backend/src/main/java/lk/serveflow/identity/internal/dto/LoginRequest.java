package lk.serveflow.identity.internal.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lk.serveflow.shared.validation.MaxUtf8Bytes;

/** {@code POST /api/v1/auth/login} body (FR-001, issue #15). */
public record LoginRequest(
        @NotBlank @Email @Size(max = 254) String email,
        // BCrypt reads at most 72 bytes; registration never accepts a longer password.
        @NotBlank @MaxUtf8Bytes(72) String password) {

    /** Trimmed before validation, like registration, so a pasted address with stray spaces works. */
    public LoginRequest {
        email = email == null ? null : email.trim();
    }

    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=[REDACTED]]";
    }
}
