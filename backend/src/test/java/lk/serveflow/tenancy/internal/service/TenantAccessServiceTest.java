package lk.serveflow.tenancy.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Set;
import java.util.UUID;

import lk.serveflow.shared.exception.ForbiddenException;
import lk.serveflow.tenancy.api.BranchForbiddenException;
import lk.serveflow.tenancy.api.BranchNotFoundException;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Role and branch checks of {@link TenantAccessService} (FR-004, FR-006, FR-007, BR-004). */
class TenantAccessServiceTest {

    private static final UUID TENANT = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();
    private static final UUID A1 = UUID.randomUUID();
    private static final UUID A2 = UUID.randomUUID();
    private static final UUID OTHER_TENANTS_BRANCH = UUID.randomUUID();

    private final BranchRepository branches = mock(BranchRepository.class);
    private final TenantAccessService access = new TenantAccessService(branches);

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    private TenantContext withContext(TenantRole role, boolean allBranches, Set<UUID> branchIds) {
        TenantContext context = new TenantContext(TENANT, USER, role, allBranches, branchIds);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(TenantAccessService.CONTEXT_ATTRIBUTE, context);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(branches.existsByTenantIdAndId(TENANT, A1)).thenReturn(true);
        when(branches.existsByTenantIdAndId(TENANT, A2)).thenReturn(true);
        return context;
    }

    @Test
    void currentReturnsTheContextOfTheRequest() {
        TenantContext context = withContext(TenantRole.CASHIER, false, Set.of(A1));

        assertThat(access.current()).isSameAs(context);
    }

    @Test
    void currentFailsOutsideARequest() {
        assertThatThrownBy(access::current).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void currentFailsOnARequestWithoutTenantContext() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));

        assertThatThrownBy(access::current).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void requireRoleReturnsTheContextForAnAllowedRole() {
        TenantContext context = withContext(TenantRole.MANAGER, true, Set.of());

        assertThat(access.requireRole(TenantRole.OWNER, TenantRole.MANAGER)).isSameAs(context);
    }

    @Test
    void requireRoleRejectsOtherRolesWith403Forbidden() {
        withContext(TenantRole.CASHIER, false, Set.of(A1));

        assertThatThrownBy(() -> access.requireRole(TenantRole.OWNER, TenantRole.MANAGER))
            .isInstanceOf(ForbiddenException.class)
            .extracting("code").isEqualTo("FORBIDDEN");
    }

    @Test
    void requireBranchPassesForAnAssignedBranch() {
        withContext(TenantRole.CASHIER, false, Set.of(A1));

        assertThatCode(() -> access.requireBranch(A1)).doesNotThrowAnyException();
    }

    @Test
    void requireBranchRejectsAnUnassignedBranchOfTheTenantWith403_BR004() {
        withContext(TenantRole.MANAGER, false, Set.of(A1));

        assertThatThrownBy(() -> access.requireBranch(A2))
            .isInstanceOf(BranchForbiddenException.class)
            .extracting("code").isEqualTo("BRANCH_FORBIDDEN");
    }

    @Test
    void requireBranchRejectsAnotherTenantsBranchWith404_FR007() {
        withContext(TenantRole.OWNER, true, Set.of());

        assertThatThrownBy(() -> access.requireBranch(OTHER_TENANTS_BRANCH))
            .isInstanceOf(BranchNotFoundException.class)
            .extracting("code").isEqualTo("BRANCH_NOT_FOUND");
    }

    @Test
    void restrictedMemberGets404NotForbiddenForAnotherTenantsBranch() {
        withContext(TenantRole.CASHIER, false, Set.of(A1));

        assertThatThrownBy(() -> access.requireBranch(OTHER_TENANTS_BRANCH)).isInstanceOf(BranchNotFoundException.class);
    }

    @Test
    void ownerAndAllBranchesMembersPassForEveryBranchOfTheTenant() {
        withContext(TenantRole.OWNER, false, Set.of());
        assertThatCode(() -> {
            access.requireBranch(A1);
            access.requireBranch(A2);
        }).doesNotThrowAnyException();

        withContext(TenantRole.KITCHEN_STAFF, true, Set.of());
        assertThatCode(() -> access.requireBranch(A2)).doesNotThrowAnyException();
    }

    @Test
    void nullBranchIdIs404WithoutAQuery() {
        withContext(TenantRole.OWNER, true, Set.of());

        assertThatThrownBy(() -> access.requireBranch(null)).isInstanceOf(BranchNotFoundException.class);
        verify(branches, never()).existsByTenantIdAndId(any(), any());
    }

    @Test
    void branchExistenceIsCheckedInTheContextTenantOnly() {
        withContext(TenantRole.OWNER, true, Set.of());

        access.requireBranch(A1);

        verify(branches).existsByTenantIdAndId(TENANT, A1);
    }
}
