package lk.serveflow.tenancy.internal.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

/** BR-004 / {@code ck_tenant_memberships_owner_all}: an OWNER always has all branches. */
class TenantMembershipTest {

    private final UUID tenantId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @Test
    void ownerIsForcedToAllBranchesInTheConstructor() {
        TenantMembership owner = new TenantMembership(tenantId, userId, MembershipRole.OWNER, false);

        assertThat(owner.isAllBranches()).isTrue();
    }

    @Test
    void ownerCannotBeRestrictedToBranches() {
        TenantMembership owner = new TenantMembership(tenantId, userId, MembershipRole.OWNER, true);

        owner.setAllBranches(false);

        assertThat(owner.isAllBranches()).isTrue();
    }

    @Test
    void promotingToOwnerGrantsAllBranches() {
        TenantMembership membership = new TenantMembership(tenantId, userId, MembershipRole.MANAGER, false);

        membership.setRole(MembershipRole.OWNER);

        assertThat(membership.isAllBranches()).isTrue();
    }

    @Test
    void nonOwnerCanBeRestrictedToBranches() {
        TenantMembership manager = new TenantMembership(tenantId, userId, MembershipRole.MANAGER, true);

        manager.setAllBranches(false);

        assertThat(manager.isAllBranches()).isFalse();
    }
}
