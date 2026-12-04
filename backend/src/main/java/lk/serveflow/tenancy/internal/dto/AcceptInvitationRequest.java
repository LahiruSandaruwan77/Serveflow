package lk.serveflow.tenancy.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.shared.validation.MaxUtf8Bytes;

/**
 * {@code POST /api/v1/invitations/{token}/accept} body for a new account (FR-074, UC-10). Same rules
 * as the owner at registration. Ignored when the request carries an access token.
 */
public record AcceptInvitationRequest(
        @NotBlank @Size(max = 150) String fullName,
        // NFR-002: 8+ characters; BCrypt reads at most 72 bytes.
        @NotNull @Size(min = 8, message = "must be at least 8 characters") @MaxUtf8Bytes(72) String password,
        @Size(max = 30) String phone) {

    @Override
    public String toString() {
        return "AcceptInvitationRequest[fullName=" + fullName + ", password=[REDACTED], phone=" + phone + "]";
    }
}
