package lk.serveflow.tenancy.internal.repository;

import java.util.UUID;

import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.TenantStatus;

/** A tenant membership with the tenant's name, slug and status, for {@code GET /me}. */
public record MembershipWithTenant(
        UUID membershipId,
        UUID tenantId,
        String tenantName,
        String tenantSlug,
        TenantStatus tenantStatus,
        MembershipRole role,
        boolean allBranches) {
}
