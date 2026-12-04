package lk.serveflow.tenancy.internal.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.tenancy.internal.model.MembershipRole;

/**
 * {@code POST /api/v1/tenants/{tenantId}/invitations} body (FR-074, UC-10).
 *
 * <p>Rules that depend on several fields are checked by the service, also as 400
 * {@code VALIDATION_FAILED}: when {@code allBranches} is {@code false} (and the role is not OWNER),
 * {@code branchIds} must name at least one branch, without duplicates. When {@code allBranches} is
 * {@code true}, or the role is OWNER, {@code branchIds} is ignored.
 *
 * @param allBranches optional, default {@code false}
 * @param branchIds   optional when {@code allBranches} is {@code true}
 */
public record IssueInvitationRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull MembershipRole role,
        Boolean allBranches,
        @Size(max = 100) List<@NotNull UUID> branchIds) {

    /** Trimmed before validation, so a pasted address with stray spaces is accepted. */
    public IssueInvitationRequest {
        email = email == null ? null : email.trim();
    }

    public boolean allBranchesRequested() {
        return Boolean.TRUE.equals(allBranches);
    }
}
