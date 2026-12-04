package lk.serveflow.tenancy.internal.dto;

import java.util.UUID;

/**
 * {@code POST /api/v1/invitations/{token}/accept} result (FR-074). Accepting never logs anyone in:
 * a new user logs in with the password they just set, then opens this tenant.
 */
public record AcceptInvitationResponse(UUID tenantId, String tenantSlug) {
}
