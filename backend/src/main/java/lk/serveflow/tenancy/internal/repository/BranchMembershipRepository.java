package lk.serveflow.tenancy.internal.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lk.serveflow.tenancy.internal.model.BranchMembership;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Tenant-owned (ADR-01): finders take the tenant id from the resolved tenant context, never
 * from request input.
 */
public interface BranchMembershipRepository extends Repository<BranchMembership, UUID> {

    <S extends BranchMembership> S save(S branchMembership);

    /**
     * Removes every branch assignment of one membership, before its branches are replaced (e.g. when
     * an invitation reactivates an INACTIVE membership, decision D9). The membership itself is never
     * deleted (ADR-12). Pending changes are flushed first, so the new assignments are inserted after.
     *
     * @return the number of assignments removed
     */
    @Modifying(flushAutomatically = true)
    @Query("delete from BranchMembership bm where bm.tenantId = :tenantId and bm.membershipId = :membershipId")
    int deleteAllByTenantIdAndMembershipId(@Param("tenantId") UUID tenantId, @Param("membershipId") UUID membershipId);

    Optional<BranchMembership> findByTenantIdAndId(UUID tenantId, UUID id);

    List<BranchMembership> findAllByTenantIdAndMembershipId(UUID tenantId, UUID membershipId);

    /** Only the assigned branch ids, for the tenant context of a branch-restricted membership (BR-004). */
    @Query("select bm.branchId from BranchMembership bm where bm.tenantId = :tenantId and bm.membershipId = :membershipId")
    List<UUID> findBranchIds(@Param("tenantId") UUID tenantId, @Param("membershipId") UUID membershipId);

    /** Branch assignments of several memberships of one tenant in one query (staff list, NFR-011). */
    List<BranchMembership> findAllByTenantIdAndMembershipIdIn(UUID tenantId, Collection<UUID> membershipIds);

    /**
     * Branch assignments of several memberships at once ({@code GET /me}). Both id sets must come
     * from the authenticated user's own memberships, never from request input.
     */
    List<BranchMembership> findAllByTenantIdInAndMembershipIdIn(Collection<UUID> tenantIds,
                                                                Collection<UUID> membershipIds);
}
