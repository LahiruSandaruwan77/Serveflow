package lk.serveflow.tenancy.api;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The caller's membership in the tenant named in the request path (ADR-02, BR-003), resolved from
 * the database on every {@code /api/v1/tenants/{tenantId}/**} request. Only built for an ACTIVE
 * user with an ACTIVE membership in an ACTIVE tenant. Get it from {@link TenantAccess#current()}.
 *
 * <p>Services take the tenant id from here, never from request bodies or DTOs (ADR-01).
 *
 * @param allBranches {@code true} if the membership covers every branch of the tenant; always
 *                    {@code true} for an OWNER (BR-004)
 * @param branchIds   the assigned branches when {@code allBranches} is {@code false}; empty otherwise
 */
public record TenantContext(UUID tenantId, UUID userId, TenantRole role, boolean allBranches, Set<UUID> branchIds) {

    public TenantContext {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(role, "role");
        allBranches = allBranches || role == TenantRole.OWNER;
        branchIds = allBranches || branchIds == null ? Set.of() : Set.copyOf(branchIds);
    }

    /**
     * Whether the membership covers {@code branchId}. Does not check that the branch exists or
     * belongs to this tenant; {@link TenantAccess#requireBranch} does both.
     */
    public boolean canAccessBranch(UUID branchId) {
        return branchId != null && (allBranches || branchIds.contains(branchId));
    }

    public boolean hasRole(TenantRole... roles) {
        for (TenantRole allowed : roles) {
            if (role == allowed) {
                return true;
            }
        }
        return false;
    }
}
