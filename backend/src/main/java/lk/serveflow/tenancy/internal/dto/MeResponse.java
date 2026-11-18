package lk.serveflow.tenancy.internal.dto;

import java.util.List;
import java.util.UUID;

import lk.serveflow.identity.api.UserPlatformRole;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.TenantStatus;

/**
 * {@code GET /api/v1/me} response (FR-070, issue #15): the user and their ACTIVE memberships.
 * Never contains the password hash or any token.
 */
public record MeResponse(
        UUID id,
        String email,
        String fullName,
        UserPlatformRole platformRole,
        boolean mustChangePassword,
        List<Membership> memberships) {

    /**
     * @param tenantStatus included so the UI can explain why a SUSPENDED tenant is blocked
     * @param branchIds    the assigned branches when {@code allBranches} is false; empty otherwise
     */
    public record Membership(
            UUID tenantId,
            String tenantName,
            String tenantSlug,
            TenantStatus tenantStatus,
            MembershipRole role,
            boolean allBranches,
            List<UUID> branchIds) {
    }
}
