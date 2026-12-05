package lk.serveflow.tenancy.internal.dto;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lk.serveflow.identity.api.UserSummary;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.MembershipStatus;
import lk.serveflow.tenancy.internal.model.TenantMembership;

/**
 * A staff member: one membership of the tenant with its user (FR-018). The user's details come from
 * {@code identity.api.UserAccounts}; never the password hash or anything token-like (NFR-008).
 *
 * @param branchIds the assigned branches, sorted; empty when {@code allBranches} is {@code true}
 */
public record MemberResponse(
        UUID membershipId,
        UUID userId,
        String fullName,
        String email,
        @Schema(nullable = true) String phone,
        MembershipRole role,
        boolean allBranches,
        List<UUID> branchIds,
        @Schema(description = "ACTIVE or INACTIVE; an INACTIVE member cannot use this tenant") MembershipStatus status,
        @Schema(nullable = true, description = "Last successful login, in any tenant; null if never")
        Instant lastLoginAt) {

    public static MemberResponse of(TenantMembership membership, Collection<UUID> branchIds, UserSummary user) {
        List<UUID> branches = membership.isAllBranches()
            ? List.of()
            : branchIds.stream().sorted(Comparator.comparing(UUID::toString)).toList();
        return new MemberResponse(membership.getId(), membership.getUserId(), user.fullName(), user.email(),
            user.phone(), membership.getRole(), membership.isAllBranches(), branches, membership.getStatus(),
            user.lastLoginAt());
    }
}
