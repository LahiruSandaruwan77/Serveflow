package lk.serveflow.tenancy.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import lk.serveflow.identity.api.AccountInactiveException;
import lk.serveflow.identity.api.PasswordChangeRequiredException;
import lk.serveflow.identity.api.UserAccountStatus;
import lk.serveflow.identity.api.UserAccounts;
import lk.serveflow.identity.api.UserPlatformRole;
import lk.serveflow.identity.api.UserSummary;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.exception.MembershipInactiveException;
import lk.serveflow.tenancy.internal.exception.TenantNotFoundException;
import lk.serveflow.tenancy.internal.exception.TenantSuspendedException;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.MembershipStatus;
import lk.serveflow.tenancy.internal.model.TenantStatus;
import lk.serveflow.tenancy.internal.repository.BranchMembershipRepository;
import lk.serveflow.tenancy.internal.repository.MembershipAccess;
import lk.serveflow.tenancy.internal.repository.TenantMembershipRepository;
import org.junit.jupiter.api.Test;

/** Order of the tenant-context checks and the queries they need (ADR-02, FR-005, FR-008, FR-071, BR-031). */
class TenantContextResolverTest {

    private static final UUID TENANT = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();
    private static final UUID MEMBERSHIP = UUID.randomUUID();
    private static final UUID A1 = UUID.randomUUID();

    private final TenantMembershipRepository memberships = mock(TenantMembershipRepository.class);
    private final BranchMembershipRepository branchMemberships = mock(BranchMembershipRepository.class);
    private final UserAccounts userAccounts = mock(UserAccounts.class);
    private final TenantContextResolver resolver = new TenantContextResolver(memberships, branchMemberships, userAccounts);

    private void membership(MembershipRole role, boolean allBranches, MembershipStatus status, TenantStatus tenant) {
        when(memberships.findAccess(TENANT, USER))
            .thenReturn(Optional.of(new MembershipAccess(MEMBERSHIP, role, allBranches, status, tenant)));
    }

    private void user(UserAccountStatus status) {
        user(status, false);
    }

    private void user(UserAccountStatus status, boolean mustChangePassword) {
        when(userAccounts.findUser(USER)).thenReturn(Optional.of(new UserSummary(
            USER, "nimal@example.lk", "Nimal Perera", status, UserPlatformRole.NONE, mustChangePassword, null, null)));
    }

    @Test
    void resolvesAnOwnerWithoutQueryingBranches() {
        membership(MembershipRole.OWNER, true, MembershipStatus.ACTIVE, TenantStatus.ACTIVE);
        user(UserAccountStatus.ACTIVE);

        TenantContext context = resolver.resolve(TENANT, USER);

        assertThat(context).isEqualTo(new TenantContext(TENANT, USER, TenantRole.OWNER, true, Set.of()));
        verify(branchMemberships, never()).findBranchIds(any(), any());
    }

    @Test
    void resolvesARestrictedMemberWithTheirBranches() {
        membership(MembershipRole.CASHIER, false, MembershipStatus.ACTIVE, TenantStatus.ACTIVE);
        user(UserAccountStatus.ACTIVE);
        when(branchMemberships.findBranchIds(TENANT, MEMBERSHIP)).thenReturn(List.of(A1));

        TenantContext context = resolver.resolve(TENANT, USER);

        assertThat(context.role()).isEqualTo(TenantRole.CASHIER);
        assertThat(context.allBranches()).isFalse();
        assertThat(context.branchIds()).containsExactly(A1);
    }

    @Test
    void noMembershipIs404BeforeAnyOtherCheck() {
        when(memberships.findAccess(TENANT, USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> resolver.resolve(TENANT, USER)).isInstanceOf(TenantNotFoundException.class);
        verify(userAccounts, never()).findUser(any());
    }

    @Test
    void inactiveUserComesBeforeInactiveMembershipAndSuspension() {
        membership(MembershipRole.MANAGER, true, MembershipStatus.INACTIVE, TenantStatus.SUSPENDED);
        user(UserAccountStatus.INACTIVE);

        assertThatThrownBy(() -> resolver.resolve(TENANT, USER)).isInstanceOf(AccountInactiveException.class);
    }

    @Test
    void inactiveUserComesBeforeAForcedPasswordChange() {
        membership(MembershipRole.MANAGER, true, MembershipStatus.ACTIVE, TenantStatus.ACTIVE);
        user(UserAccountStatus.INACTIVE, true);

        assertThatThrownBy(() -> resolver.resolve(TENANT, USER)).isInstanceOf(AccountInactiveException.class);
    }

    @Test
    void forcedPasswordChangeIs403_FR071() {
        membership(MembershipRole.OWNER, true, MembershipStatus.ACTIVE, TenantStatus.ACTIVE);
        user(UserAccountStatus.ACTIVE, true);

        assertThatThrownBy(() -> resolver.resolve(TENANT, USER))
            .isInstanceOf(PasswordChangeRequiredException.class)
            .extracting("code").isEqualTo("PASSWORD_CHANGE_REQUIRED");
        verify(branchMemberships, never()).findBranchIds(any(), any());
    }

    @Test
    void forcedPasswordChangeComesBeforeInactiveMembershipAndSuspension() {
        membership(MembershipRole.MANAGER, false, MembershipStatus.INACTIVE, TenantStatus.SUSPENDED);
        user(UserAccountStatus.ACTIVE, true);

        assertThatThrownBy(() -> resolver.resolve(TENANT, USER)).isInstanceOf(PasswordChangeRequiredException.class);
    }

    @Test
    void noMembershipIs404EvenWithAForcedPasswordChange() {
        when(memberships.findAccess(TENANT, USER)).thenReturn(Optional.empty());
        user(UserAccountStatus.ACTIVE, true);

        assertThatThrownBy(() -> resolver.resolve(TENANT, USER)).isInstanceOf(TenantNotFoundException.class);
    }

    @Test
    void inactiveMembershipComesBeforeSuspension() {
        membership(MembershipRole.MANAGER, true, MembershipStatus.INACTIVE, TenantStatus.SUSPENDED);
        user(UserAccountStatus.ACTIVE);

        assertThatThrownBy(() -> resolver.resolve(TENANT, USER)).isInstanceOf(MembershipInactiveException.class);
    }

    @Test
    void suspendedTenantIs403_BR031() {
        membership(MembershipRole.OWNER, true, MembershipStatus.ACTIVE, TenantStatus.SUSPENDED);
        user(UserAccountStatus.ACTIVE);

        assertThatThrownBy(() -> resolver.resolve(TENANT, USER)).isInstanceOf(TenantSuspendedException.class);
    }

    @Test
    void publicRolesMatchMembershipRoles() {
        assertThat(Arrays.stream(TenantRole.values()).map(Enum::name))
            .containsExactlyElementsOf(Arrays.stream(MembershipRole.values()).map(Enum::name).toList());
    }
}
