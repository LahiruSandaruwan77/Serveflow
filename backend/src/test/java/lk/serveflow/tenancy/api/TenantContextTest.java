package lk.serveflow.tenancy.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** {@link TenantContext#canAccessBranch} and its invariants (BR-004). */
class TenantContextTest {

    private static final UUID TENANT = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();
    private static final UUID A1 = UUID.randomUUID();
    private static final UUID A2 = UUID.randomUUID();

    @Test
    void ownerAlwaysHasEveryBranch_BR004() {
        TenantContext owner = new TenantContext(TENANT, USER, TenantRole.OWNER, false, Set.of(A1));

        assertThat(owner.allBranches()).isTrue();
        assertThat(owner.branchIds()).isEmpty();
        assertThat(owner.canAccessBranch(A1)).isTrue();
        assertThat(owner.canAccessBranch(A2)).isTrue();
        assertThat(owner.canAccessBranch(UUID.randomUUID())).isTrue();
    }

    @Test
    void allBranchesMemberCanAccessAnyBranch() {
        TenantContext manager = new TenantContext(TENANT, USER, TenantRole.MANAGER, true, Set.of());

        assertThat(manager.canAccessBranch(A1)).isTrue();
        assertThat(manager.canAccessBranch(A2)).isTrue();
    }

    @Test
    void restrictedMemberCanAccessOnlyAssignedBranches_BR004() {
        TenantContext cashier = new TenantContext(TENANT, USER, TenantRole.CASHIER, false, Set.of(A1));

        assertThat(cashier.canAccessBranch(A1)).isTrue();
        assertThat(cashier.canAccessBranch(A2)).isFalse();
        assertThat(cashier.branchIds()).containsExactly(A1);
    }

    @Test
    void restrictedMemberWithoutAssignmentsCanAccessNothing() {
        TenantContext kitchen = new TenantContext(TENANT, USER, TenantRole.KITCHEN_STAFF, false, null);

        assertThat(kitchen.branchIds()).isEmpty();
        assertThat(kitchen.canAccessBranch(A1)).isFalse();
    }

    @Test
    void nullBranchIsNeverAccessible() {
        assertThat(new TenantContext(TENANT, USER, TenantRole.OWNER, true, Set.of()).canAccessBranch(null)).isFalse();
        assertThat(new TenantContext(TENANT, USER, TenantRole.CASHIER, false, Set.of(A1)).canAccessBranch(null))
            .isFalse();
    }

    @Test
    void allBranchesDiscardsAnyBranchIds() {
        TenantContext manager = new TenantContext(TENANT, USER, TenantRole.MANAGER, true, Set.of(A1));

        assertThat(manager.branchIds()).isEmpty();
    }

    @Test
    void branchIdsAreCopiedAndImmutable() {
        Set<UUID> ids = new HashSet<>(Set.of(A1));
        TenantContext cashier = new TenantContext(TENANT, USER, TenantRole.CASHIER, false, ids);

        ids.add(A2);

        assertThat(cashier.canAccessBranch(A2)).isFalse();
        assertThatThrownBy(() -> cashier.branchIds().add(A2)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void hasRoleMatchesAnyOfTheGivenRoles() {
        TenantContext cashier = new TenantContext(TENANT, USER, TenantRole.CASHIER, false, Set.of(A1));

        assertThat(cashier.hasRole(TenantRole.OWNER, TenantRole.CASHIER)).isTrue();
        assertThat(cashier.hasRole(TenantRole.OWNER, TenantRole.MANAGER)).isFalse();
        assertThat(cashier.hasRole()).isFalse();
    }

    @Test
    void requiresTenantUserAndRole() {
        assertThatThrownBy(() -> new TenantContext(null, USER, TenantRole.OWNER, true, Set.of()))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TenantContext(TENANT, null, TenantRole.OWNER, true, Set.of()))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TenantContext(TENANT, USER, null, true, Set.of()))
            .isInstanceOf(NullPointerException.class);
    }
}
