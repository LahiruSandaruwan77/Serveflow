package lk.serveflow.tenancy.internal.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A newly issued password-reset link for a staff member (FR-075). The only place the link ever
 * appears: it is not stored (only its token's hash is), logged or audited. {@code toString} never
 * prints it.
 *
 * @param resetUrl  the single-use link to hand to the staff member
 * @param expiresAt when the link stops working (24 hours after issue)
 */
public record PasswordResetLinkResponse(
        @Schema(description = "The single-use link to share. Shown only in this response.") String resetUrl,
        Instant expiresAt) {

    @Override
    public String toString() {
        return "PasswordResetLinkResponse[resetUrl=[REDACTED], expiresAt=" + expiresAt + "]";
    }
}
