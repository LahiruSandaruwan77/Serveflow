package lk.serveflow.tenancy.internal.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lk.serveflow.tenancy.internal.model.Branch;
import lk.serveflow.tenancy.internal.model.BranchStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Tenant-owned (ADR-01): every finder takes the tenant id from the resolved tenant context,
 * never from request input. No delete (ADR-12).
 */
public interface BranchRepository extends Repository<Branch, UUID> {

    <S extends Branch> S save(S branch);

    /** Saves and flushes, so a duplicate code surfaces here as {@code DataIntegrityViolationException}. */
    <S extends Branch> S saveAndFlush(S branch);

    Optional<Branch> findByTenantIdAndId(UUID tenantId, UUID id);

    boolean existsByTenantIdAndId(UUID tenantId, UUID id);

    /**
     * The branch's restaurant and status in one query, as a projection, so a caller in another module's
     * transaction never gets a managed {@code Branch} (used by {@code TenantAccess#requireBranchRef}).
     */
    @Query("""
        select new lk.serveflow.tenancy.internal.repository.BranchScope(b.id, b.restaurantId, b.status)
        from Branch b where b.tenantId = :tenantId and b.id = :id
        """)
    Optional<BranchScope> findScope(@Param("tenantId") UUID tenantId, @Param("id") UUID id);

    List<Branch> findAllByTenantId(UUID tenantId);

    List<Branch> findAllByTenantIdAndRestaurantId(UUID tenantId, UUID restaurantId);

    /**
     * How many of {@code ids} are branches of the tenant with this status. Ids of other tenants'
     * branches are not counted. Used to check branch ids from a request body (e.g. invitations).
     */
    long countByTenantIdAndIdInAndStatus(UUID tenantId, Collection<UUID> ids, BranchStatus status);

    /**
     * Whether any of {@code ids} (in any status) is a branch of this restaurant of the tenant. Used with
     * the caller's assigned branch ids from the tenant context (decision D3).
     */
    boolean existsByTenantIdAndRestaurantIdAndIdIn(UUID tenantId, UUID restaurantId, Collection<UUID> ids);

    /** How many of the restaurant's branches have this status; used before deactivating a restaurant. */
    long countByTenantIdAndRestaurantIdAndStatus(UUID tenantId, UUID restaurantId, BranchStatus status);

    /** Every branch of the tenant, ordered by name for display. */
    @Query("select b from Branch b where b.tenantId = :tenantId order by lower(b.name), b.id")
    List<Branch> findAllByTenantIdOrdered(@Param("tenantId") UUID tenantId);

    /**
     * The given branches of the tenant, ordered by name. Ids of other tenants' branches are ignored.
     * Used for branch-restricted members, with ids from their tenant context (BR-004).
     */
    @Query("select b from Branch b where b.tenantId = :tenantId and b.id in :ids order by lower(b.name), b.id")
    List<Branch> findAllByTenantIdAndIdInOrdered(@Param("tenantId") UUID tenantId, @Param("ids") Collection<UUID> ids);
}
