package lk.serveflow.tenancy.internal.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lk.serveflow.tenancy.internal.model.BranchMembership;
import org.springframework.data.repository.Repository;

/**
 * Tenant-owned (ADR-01): finders take the tenant id from the resolved tenant context, never
 * from request input. Removal is added with staff assignment (M2).
 */
public interface BranchMembershipRepository extends Repository<BranchMembership, UUID> {

    <S extends BranchMembership> S save(S branchMembership);

    Optional<BranchMembership> findByTenantIdAndId(UUID tenantId, UUID id);

    List<BranchMembership> findAllByTenantIdAndMembershipId(UUID tenantId, UUID membershipId);

    /**
     * Branch assignments of several memberships at once ({@code GET /me}). Both id sets must come
     * from the authenticated user's own memberships, never from request input.
     */
    List<BranchMembership> findAllByTenantIdInAndMembershipIdIn(Collection<UUID> tenantIds,
                                                                Collection<UUID> membershipIds);
}
