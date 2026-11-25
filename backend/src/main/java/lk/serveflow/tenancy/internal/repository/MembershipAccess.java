package lk.serveflow.tenancy.internal.repository;

import java.util.UUID;

import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.MembershipStatus;
import lk.serveflow.tenancy.internal.model.TenantStatus;

/** A user's membership in one tenant with the tenant's status, for resolving the tenant context. */
public record MembershipAccess(
        UUID membershipId,
        MembershipRole role,
        boolean allBranches,
        MembershipStatus membershipStatus,
        TenantStatus tenantStatus) {
}
