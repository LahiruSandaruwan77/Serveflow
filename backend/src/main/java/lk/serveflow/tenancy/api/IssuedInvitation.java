package lk.serveflow.tenancy.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A staff invitation that was just issued or resent, for {@link InvitationNotifier}.
 * {@link #toString()} never prints the link, which contains the secret token (NFR-008).
 *
 * @param inviteUrl the single-use link; deliver it only to {@code email}
 */
public record IssuedInvitation(
        UUID invitationId,
        UUID tenantId,
        String tenantName,
        String email,
        TenantRole role,
        String inviteUrl,
        Instant expiresAt) {

    public IssuedInvitation {
        Objects.requireNonNull(invitationId, "invitationId");
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(inviteUrl, "inviteUrl");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }

    @Override
    public String toString() {
        return "IssuedInvitation[invitationId=" + invitationId + ", tenantId=" + tenantId + ", tenantName="
            + tenantName + ", email=" + email + ", role=" + role + ", inviteUrl=[REDACTED], expiresAt="
            + expiresAt + "]";
    }
}
