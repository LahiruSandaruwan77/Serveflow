package lk.serveflow.tenancy.internal.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lk.serveflow.tenancy.internal.model.InvitationStatus;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.UserInvitation;

/**
 * An invitation as returned by issue and resend (FR-074). The only responses that carry the link:
 * the token is stored hashed, so it cannot be shown again; to get a new link the inviter resends.
 *
 * @param inviteUrl the single-use link to share with the invitee
 */
public record InvitationResponse(
        UUID id,
        String email,
        MembershipRole role,
        boolean allBranches,
        List<UUID> branchIds,
        InvitationStatus status,
        Instant expiresAt,
        @Schema(description = "The single-use link to share. Returned only by issue and resend.") String inviteUrl) {

    public static InvitationResponse of(UserInvitation invitation, Instant now, String inviteUrl) {
        return new InvitationResponse(invitation.getId(), invitation.getEmail(), invitation.getRole(),
            invitation.isAllBranches(), invitation.getBranchIds(), invitation.effectiveStatus(now),
            invitation.getExpiresAt(), inviteUrl);
    }

    @Override
    public String toString() {
        return "InvitationResponse[id=" + id + ", email=" + email + ", role=" + role + ", status=" + status
            + ", inviteUrl=[REDACTED]]";
    }
}
