package lk.serveflow.tenancy.internal.dto;

import java.time.Instant;

import lk.serveflow.tenancy.internal.model.MembershipRole;

/**
 * {@code GET /api/v1/invitations/{token}} (FR-074): what the invitee sees before joining.
 *
 * @param accountExists whether the email already has an account: if so, the invitee logs in and
 *                      accepts with their access token; otherwise they set a password
 */
public record InvitationPreviewResponse(
        String tenantName,
        String email,
        MembershipRole role,
        boolean accountExists,
        Instant expiresAt) {
}
