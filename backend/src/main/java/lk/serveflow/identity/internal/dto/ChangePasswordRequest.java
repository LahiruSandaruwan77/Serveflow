package lk.serveflow.identity.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.shared.validation.MaxUtf8Bytes;

/** {@code POST /api/v1/me/password} body (FR-071, issue #30). */
public record ChangePasswordRequest(
        // BCrypt reads at most 72 bytes; no stored password is longer.
        @NotBlank @MaxUtf8Bytes(72) String currentPassword,
        // NFR-002: at least 8 characters; at most 72 UTF-8 bytes, like registration.
        @NotNull @Size(min = 8, message = "must be at least 8 characters") @MaxUtf8Bytes(72) String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequest[currentPassword=[REDACTED], newPassword=[REDACTED]]";
    }
}
