package lk.serveflow.tenancy.internal.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.MembershipStatus;
import lk.serveflow.tenancy.internal.model.TenantMembership;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Tenant-owned (ADR-01): finders take the tenant id from the resolved tenant context, never
 * from request input. No delete: memberships are deactivated (ADR-12).
 */
public interface TenantMembershipRepository extends Repository<TenantMembership, UUID> {

    <S extends TenantMembership> S save(S membership);

    /**
     * Saves and flushes, so a duplicate (tenant, user) membership surfaces here as
     * {@code DataIntegrityViolationException}.
     */
    <S extends TenantMembership> S saveAndFlush(S membership);

    Optional<TenantMembership> findByTenantIdAndId(UUID tenantId, UUID id);

    /**
     * {@code SELECT … FOR UPDATE}, so two changes to one member run one after the other (FR-018).
     * Needs a transaction. When it is used together with {@link #lockActiveOwnerIds}, that one must
     * run first, so every request takes the locks in the same order.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from TenantMembership m where m.tenantId = :tenantId and m.id = :id")
    Optional<TenantMembership> findForUpdateByTenantIdAndId(@Param("tenantId") UUID tenantId, @Param("id") UUID id);

    /**
     * Locks the tenant's ACTIVE OWNER memberships ({@code FOR UPDATE}, ordered by id so two requests
     * lock them in the same order and cannot deadlock) and returns their ids. Taken before a change
     * that could remove an active owner, so the last-owner check sees every concurrent change
     * (FR-018, FR-019). Needs a transaction.
     */
    @Query(value = """
        select m.id from tenant_memberships m
        where m.tenant_id = :tenantId and m.role = 'OWNER' and m.status = 'ACTIVE'
        order by m.id
        for update
        """, nativeQuery = true)
    List<UUID> lockActiveOwnerIds(@Param("tenantId") UUID tenantId);

    long countByTenantIdAndRoleAndStatus(UUID tenantId, MembershipRole role, MembershipStatus status);

    /**
     * Whether the user also belongs to any other tenant, with a membership of any status (FR-075): a
     * reset link issued in {@code tenantId} must not be able to take over the account elsewhere.
     */
    boolean existsByUserIdAndTenantIdNot(UUID userId, UUID tenantId);

    /**
     * The tenant's memberships for the staff list (FR-018), optionally filtered by role and status;
     * {@code null} means no filter. Unsorted: the list is sorted and paged in memory.
     */
    @Query("""
        select m from TenantMembership m
        where m.tenantId = :tenantId
          and (:role is null or m.role = :role)
          and (:status is null or m.status = :status)
        """)
    List<TenantMembership> findForStaffList(@Param("tenantId") UUID tenantId, @Param("role") MembershipRole role,
                                            @Param("status") MembershipStatus status);

    List<TenantMembership> findAllByTenantId(UUID tenantId);

    Optional<TenantMembership> findByTenantIdAndUserId(UUID tenantId, UUID userId);

    /**
     * All tenants a user belongs to, for login and tenant switching (FR-019, FR-070). The only finder
     * not scoped by tenant: the caller is the authenticated user, before a tenant is chosen.
     */
    List<TenantMembership> findAllByUserId(UUID userId);

    /**
     * The user's memberships with the given status, with tenant details, ordered by tenant name
     * (FR-070, {@code GET /me}). Like {@link #findAllByUserId}, scoped by the authenticated user
     * rather than a tenant. Tenants of every status are included, so the UI can explain a suspension.
     */
    @Query("""
        select new lk.serveflow.tenancy.internal.repository.MembershipWithTenant(
            m.id, t.id, t.name, t.slug, t.status, m.role, m.allBranches)
        from TenantMembership m join Tenant t on t.id = m.tenantId
        where m.userId = :userId and m.status = :status
        order by lower(t.name), t.id
        """)
    List<MembershipWithTenant> findWithTenantByUserIdAndStatus(@Param("userId") UUID userId,
                                                                @Param("status") MembershipStatus status);

    /**
     * The user's membership in one tenant, of any status, with the tenant's status: one query per
     * tenant-scoped request (ADR-02). {@code tenantId} comes from the request path and
     * {@code userId} from the validated access token.
     */
    @Query("""
        select new lk.serveflow.tenancy.internal.repository.MembershipAccess(
            m.id, m.role, m.allBranches, m.status, t.status)
        from TenantMembership m join Tenant t on t.id = m.tenantId
        where m.tenantId = :tenantId and m.userId = :userId
        """)
    Optional<MembershipAccess> findAccess(@Param("tenantId") UUID tenantId, @Param("userId") UUID userId);
}
