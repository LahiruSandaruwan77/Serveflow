package lk.serveflow.tenancy.internal.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import lk.serveflow.tenancy.internal.model.InvitationStatus;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.UserInvitation;

/**
 * An invitation in {@code GET /api/v1/tenants/{tenantId}/invitations} (FR-074). Never carries the
 * link, token or hash. {@code status} is the effective status: a PENDING invitation past its expiry
 * is {@code EXPIRED} (BR-036).
 *
 * @param invitedBy the user id of whoever issued (or last resent) the invitation
 */
public record InvitationListItem(
        UUID id,
        String email,
        MembershipRole role,
        boolean allBranches,
        List<UUID> branchIds,
        InvitationStatus status,
        Instant expiresAt,
        Instant createdAt,
        UUID invitedBy,
        Instant acceptedAt) {

    public static InvitationListItem of(UserInvitation invitation, Instant now) {
        return new InvitationListItem(invitation.getId(), invitation.getEmail(), invitation.getRole(),
            invitation.isAllBranches(), invitation.getBranchIds(), invitation.effectiveStatus(now),
            invitation.getExpiresAt(), invitation.getCreatedAt(), invitation.getInvitedBy(),
            invitation.getAcceptedAt());
    }
}
