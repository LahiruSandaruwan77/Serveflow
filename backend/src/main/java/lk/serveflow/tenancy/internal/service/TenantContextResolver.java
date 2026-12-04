package lk.serveflow.tenancy.internal.service;

import java.util.Set;
import java.util.UUID;

import lk.serveflow.identity.api.AccountInactiveException;
import lk.serveflow.identity.api.PasswordChangeRequiredException;
import lk.serveflow.identity.api.UserAccounts;
import lk.serveflow.identity.api.UserSummary;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.exception.MembershipInactiveException;
import lk.serveflow.tenancy.internal.exception.TenantNotFoundException;
import lk.serveflow.tenancy.internal.exception.TenantSuspendedException;
import lk.serveflow.tenancy.internal.model.MembershipStatus;
import lk.serveflow.tenancy.internal.model.TenantStatus;
import lk.serveflow.tenancy.internal.repository.BranchMembershipRepository;
import lk.serveflow.tenancy.internal.repository.MembershipAccess;
import lk.serveflow.tenancy.internal.repository.TenantMembershipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the {@link TenantContext} for a tenant-scoped request from the database (ADR-02, ADR-03).
 * Nothing is cached, so deactivating a user or membership, or suspending a tenant, takes effect on
 * the caller's next request (FR-008).
 *
 * <p>Checks, in order: membership exists (404 {@code TENANT_NOT_FOUND}, also for a SUPER_ADMIN
 * without one, SRS 2.4.1), user active (403 {@code ACCOUNT_INACTIVE}), no forced password change
 * pending (403 {@code PASSWORD_CHANGE_REQUIRED}, FR-071), membership active (403
 * {@code MEMBERSHIP_INACTIVE}), tenant active (403 {@code TENANT_SUSPENDED}, BR-031).
 *
 * <p>Queries: membership with tenant status, the user (through {@code identity.api}), and the
 * assigned branch ids only for a branch-restricted membership.
 */
@Service
public class TenantContextResolver {

    private final TenantMembershipRepository memberships;
    private final BranchMembershipRepository branchMemberships;
    private final UserAccounts userAccounts;

    TenantContextResolver(TenantMembershipRepository memberships, BranchMembershipRepository branchMemberships,
                          UserAccounts userAccounts) {
        this.memberships = memberships;
        this.branchMemberships = branchMemberships;
        this.userAccounts = userAccounts;
    }

    @Transactional(readOnly = true)
    public TenantContext resolve(UUID tenantId, UUID userId) {
        MembershipAccess membership = memberships.findAccess(tenantId, userId)
            .orElseThrow(TenantNotFoundException::new);
        UserSummary user = userAccounts.findUser(userId).orElseThrow(TenantNotFoundException::new);
        if (!user.isActive()) {
            throw new AccountInactiveException();
        }
        if (user.mustChangePassword()) {
            throw new PasswordChangeRequiredException();
        }
        if (membership.membershipStatus() != MembershipStatus.ACTIVE) {
            throw new MembershipInactiveException();
        }
        if (membership.tenantStatus() != TenantStatus.ACTIVE) {
            throw new TenantSuspendedException();
        }
        Set<UUID> branchIds = membership.allBranches()
            ? Set.of()
            : Set.copyOf(branchMemberships.findBranchIds(tenantId, membership.membershipId()));
        return new TenantContext(tenantId, userId, TenantRole.valueOf(membership.role().name()),
            membership.allBranches(), branchIds);
    }
}
