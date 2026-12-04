package lk.serveflow.tenancy.internal.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import lk.serveflow.tenancy.internal.model.UserInvitation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Staff invitations (FR-074, BR-036). Tenant-owned (ADR-01): the tenant-side finders take the tenant
 * id from the resolved tenant context, never from request input. The token-hash finders are for the
 * public invitee endpoints, where the link's token is the capability. No delete.
 *
 * <p>Email parameters must already be normalised with {@link lk.serveflow.shared.Emails#normalize}.
 */
public interface UserInvitationRepository extends Repository<UserInvitation, UUID> {

    /** Status filter for {@link #search}: every status, or one effective status. */
    enum StatusFilter { ALL, PENDING, ACCEPTED, REVOKED, EXPIRED }

    /** Scope filter for {@link #search}, from the caller's membership (SRS 2.5). */
    enum Scope {
        /** Every invitation of the tenant (OWNER). */
        ALL,
        /** CASHIER and KITCHEN_STAFF invitations, any branches (MANAGER with all branches). */
        STAFF_ANY_BRANCHES,
        /** CASHIER and KITCHEN_STAFF invitations whose branches all lie in the given set (MANAGER). */
        STAFF_IN_BRANCHES
    }

    <S extends UserInvitation> S save(S invitation);

    /**
     * Saves and flushes, so a second open invitation for the same tenant and email surfaces here as a
     * {@code DataIntegrityViolationException} on {@code uq_user_invitations_pending}.
     */
    <S extends UserInvitation> S saveAndFlush(S invitation);

    Optional<UserInvitation> findByTenantIdAndId(UUID tenantId, UUID id);

    /** {@code SELECT … FOR UPDATE}, for resend and revoke. Needs a transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from UserInvitation i where i.tenantId = :tenantId and i.id = :id")
    Optional<UserInvitation> findForUpdateByTenantIdAndId(@Param("tenantId") UUID tenantId, @Param("id") UUID id);

    /**
     * The tenant's {@code PENDING} row for the email, locked (BR-036, issue). At most one exists
     * ({@code uq_user_invitations_pending}).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select i from UserInvitation i
        where i.tenantId = :tenantId and i.email = :email
          and i.status = lk.serveflow.tenancy.internal.model.InvitationStatus.PENDING
        """)
    Optional<UserInvitation> findPendingForUpdate(@Param("tenantId") UUID tenantId, @Param("email") String email);

    /** For the read-only preview. */
    Optional<UserInvitation> findByTokenHash(String tokenHash);

    /** {@code SELECT … FOR UPDATE} by token hash, for accept: concurrent accepts run one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from UserInvitation i where i.tokenHash = :tokenHash")
    Optional<UserInvitation> findForUpdateByTokenHash(@Param("tokenHash") String tokenHash);

    /**
     * One page of the tenant's invitations, filtered by <em>effective</em> status (a {@code PENDING}
     * row with {@code expires_at <= now} is {@code EXPIRED}, BR-036) and by the caller's scope.
     *
     * <p>Native because the branch scope is a jsonb containment test ({@code branch_ids <@ :branches}).
     * Sort properties are therefore column names: {@code created_at}, {@code email},
     * {@code expires_at}, {@code id}.
     *
     * @param branches JSON array of branch ids for {@link Scope#STAFF_IN_BRANCHES}, e.g.
     *                 {@code ["…"]}; ignored ({@code "[]"}) otherwise
     */
    @Query(value = """
        select i.* from user_invitations i
        where i.tenant_id = :tenantId
          and (:status = 'ALL'
               or (:status = 'PENDING' and i.status = 'PENDING' and i.expires_at > :now)
               or (:status = 'EXPIRED' and (i.status = 'EXPIRED' or (i.status = 'PENDING' and i.expires_at <= :now)))
               or (:status in ('ACCEPTED', 'REVOKED') and i.status = :status))
          and (:scope = 'ALL'
               or (i.role in ('CASHIER', 'KITCHEN_STAFF')
                   and (:scope = 'STAFF_ANY_BRANCHES'
                        or (i.all_branches = false and i.branch_ids <@ cast(:branches as jsonb)))))
        """,
        countQuery = """
        select count(*) from user_invitations i
        where i.tenant_id = :tenantId
          and (:status = 'ALL'
               or (:status = 'PENDING' and i.status = 'PENDING' and i.expires_at > :now)
               or (:status = 'EXPIRED' and (i.status = 'EXPIRED' or (i.status = 'PENDING' and i.expires_at <= :now)))
               or (:status in ('ACCEPTED', 'REVOKED') and i.status = :status))
          and (:scope = 'ALL'
               or (i.role in ('CASHIER', 'KITCHEN_STAFF')
                   and (:scope = 'STAFF_ANY_BRANCHES'
                        or (i.all_branches = false and i.branch_ids <@ cast(:branches as jsonb)))))
        """,
        nativeQuery = true)
    Page<UserInvitation> search(@Param("tenantId") UUID tenantId,
                                @Param("status") String status,
                                @Param("now") Instant now,
                                @Param("scope") String scope,
                                @Param("branches") String branches,
                                Pageable pageable);
}
