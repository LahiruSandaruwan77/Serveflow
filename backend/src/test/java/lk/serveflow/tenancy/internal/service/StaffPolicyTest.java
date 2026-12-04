package lk.serveflow.tenancy.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import lk.serveflow.tenancy.api.BranchForbiddenException;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.exception.CannotModifySelfException;
import lk.serveflow.tenancy.internal.exception.MemberOutOfScopeException;
import lk.serveflow.tenancy.internal.exception.RoleNotAllowedException;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import org.junit.jupiter.api.Test;

/**
 * Who may grant which role and branches, and manage which member (SRS 2.5, BR-004, FR-016–FR-018,
 * issues #31 and #32).
 */
class StaffPolicyTest {

    private static final UUID TENANT = UUID.randomUUID();
    private static final UUID A1 = UUID.randomUUID();
    private static final UUID A2 = UUID.randomUUID();

    private final StaffPolicy policy = new StaffPolicy(mock(TenantAccess.class));

    private static TenantContext context(TenantRole role, boolean allBranches, UUID... branches) {
        return new TenantContext(TENANT, UUID.randomUUID(), role, allBranches, Set.of(branches));
    }

    @Test
    void ownerMayGrantAnything() {
        TenantContext owner = context(TenantRole.OWNER, true);
        for (MembershipRole role : MembershipRole.values()) {
            assertThatCode(() -> policy.checkRole(owner, role)).doesNotThrowAnyException();
            assertThat(policy.canManage(owner, role, false, List.of(A1, A2))).isTrue();
            assertThat(policy.canManage(owner, role, true, List.of())).isTrue();
        }
        assertThatCode(() -> policy.checkBranches(owner, true, List.of())).doesNotThrowAnyException();
    }

    @Test
    void managerMayGrantOnlyStaffRoles() {
        TenantContext manager = context(TenantRole.MANAGER, false, A1);
        policy.checkRole(manager, MembershipRole.CASHIER);
        policy.checkRole(manager, MembershipRole.KITCHEN_STAFF);
        assertThatThrownBy(() -> policy.checkRole(manager, MembershipRole.MANAGER))
            .isInstanceOf(RoleNotAllowedException.class);
        assertThatThrownBy(() -> policy.checkRole(manager, MembershipRole.OWNER))
            .isInstanceOf(RoleNotAllowedException.class)
            .satisfies(ex -> assertThat(((RoleNotAllowedException) ex).getStatus().value()).isEqualTo(403));
    }

    @Test
    void branchRestrictedManagerMayGrantOnlyTheirBranches_BR004() {
        TenantContext manager = context(TenantRole.MANAGER, false, A1);
        policy.checkBranches(manager, false, List.of(A1));
        assertThatThrownBy(() -> policy.checkBranches(manager, false, List.of(A2)))
            .isInstanceOf(BranchForbiddenException.class);
        assertThatThrownBy(() -> policy.checkBranches(manager, false, List.of(A1, A2)))
            .isInstanceOf(BranchForbiddenException.class);
        assertThatThrownBy(() -> policy.checkBranches(manager, true, List.of()))
            .isInstanceOf(BranchForbiddenException.class);

        assertThat(policy.canManage(manager, MembershipRole.CASHIER, false, List.of(A1))).isTrue();
        assertThat(policy.canManage(manager, MembershipRole.KITCHEN_STAFF, false, List.of(A1))).isTrue();
        assertThat(policy.canManage(manager, MembershipRole.CASHIER, false, List.of(A1, A2))).isFalse();
        assertThat(policy.canManage(manager, MembershipRole.CASHIER, true, List.of())).isFalse();
        assertThat(policy.canManage(manager, MembershipRole.MANAGER, false, List.of(A1))).isFalse();
        assertThat(policy.canManage(manager, MembershipRole.OWNER, false, List.of(A1))).isFalse();
    }

    @Test
    void allBranchesManagerMayGrantAllBranchesButStillOnlyStaffRoles() {
        TenantContext manager = context(TenantRole.MANAGER, true);
        policy.checkBranches(manager, true, List.of());
        policy.checkBranches(manager, false, List.of(A1, A2));
        assertThat(policy.canManage(manager, MembershipRole.CASHIER, true, List.of())).isTrue();
        assertThat(policy.canManage(manager, MembershipRole.MANAGER, true, List.of())).isFalse();
    }

    @Test
    void ownerManagesEveryMember_FR018() {
        TenantContext owner = context(TenantRole.OWNER, true);
        for (MembershipRole role : MembershipRole.values()) {
            assertThatCode(() -> policy.checkCanManageMember(owner, role, false, List.of(A2)))
                .doesNotThrowAnyException();
            assertThatCode(() -> policy.checkCanManageMember(owner, role, true, List.of()))
                .doesNotThrowAnyException();
        }
    }

    @Test
    void managerManagesOnlyStaffWithinTheirBranches_SRS25() {
        TenantContext manager = context(TenantRole.MANAGER, false, A1);
        policy.checkCanManageMember(manager, MembershipRole.CASHIER, false, List.of(A1));
        policy.checkCanManageMember(manager, MembershipRole.KITCHEN_STAFF, false, List.of(A1));
        for (var outOfScope : List.<Runnable>of(
                () -> policy.checkCanManageMember(manager, MembershipRole.CASHIER, false, List.of(A2)),
                () -> policy.checkCanManageMember(manager, MembershipRole.CASHIER, false, List.of(A1, A2)),
                () -> policy.checkCanManageMember(manager, MembershipRole.CASHIER, true, List.of()),
                () -> policy.checkCanManageMember(manager, MembershipRole.MANAGER, false, List.of(A1)),
                () -> policy.checkCanManageMember(manager, MembershipRole.OWNER, true, List.of()))) {
            assertThatThrownBy(outOfScope::run).isInstanceOf(MemberOutOfScopeException.class)
                .satisfies(ex -> assertThat(((MemberOutOfScopeException) ex).getStatus().value()).isEqualTo(403));
        }
        // An all-branches cashier counts only for a manager who has all branches.
        policy.checkCanManageMember(context(TenantRole.MANAGER, true), MembershipRole.CASHIER, true, List.of());
    }

    @Test
    void nobodyManagesThemselves_FR018() {
        UUID me = UUID.randomUUID();
        assertThatThrownBy(() -> policy.checkNotSelf(me, me)).isInstanceOf(CannotModifySelfException.class)
            .satisfies(ex -> assertThat(((CannotModifySelfException) ex).getCode()).isEqualTo("CANNOT_MODIFY_SELF"));
        assertThatCode(() -> policy.checkNotSelf(me, UUID.randomUUID())).doesNotThrowAnyException();
    }

    @Test
    void cashierAndKitchenStaffMayGrantNothing() {
        for (TenantRole role : List.of(TenantRole.CASHIER, TenantRole.KITCHEN_STAFF)) {
            TenantContext staff = context(role, false, A1);
            assertThatThrownBy(() -> policy.checkRole(staff, MembershipRole.CASHIER))
                .isInstanceOf(RoleNotAllowedException.class);
            assertThat(policy.canManage(staff, MembershipRole.CASHIER, false, List.of(A1))).isFalse();
        }
    }
}
