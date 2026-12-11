package lk.serveflow.tenancy.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import lk.serveflow.shared.exception.ForbiddenException;
import lk.serveflow.tenancy.api.BranchForbiddenException;
import lk.serveflow.tenancy.api.BranchNotFoundException;
import lk.serveflow.tenancy.api.BranchRef;
import lk.serveflow.tenancy.api.RestaurantForbiddenException;
import lk.serveflow.tenancy.api.RestaurantNotFoundException;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.model.BranchStatus;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import lk.serveflow.tenancy.internal.repository.BranchScope;
import lk.serveflow.tenancy.internal.repository.RestaurantRepository;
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

    private static final UUID RESTAURANT = UUID.randomUUID();
    private static final UUID OTHER_RESTAURANT = UUID.randomUUID();

    private final BranchRepository branches = mock(BranchRepository.class);
    private final RestaurantRepository restaurants = mock(RestaurantRepository.class);
    private final TenantAccessService access = new TenantAccessService(branches, restaurants);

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
        when(restaurants.existsByTenantIdAndId(TENANT, RESTAURANT)).thenReturn(true);
        when(restaurants.existsByTenantIdAndId(TENANT, OTHER_RESTAURANT)).thenReturn(true);
        // A1 is a branch of RESTAURANT; A2 is a branch of OTHER_RESTAURANT.
        when(branches.existsByTenantIdAndRestaurantIdAndIdIn(eq(TENANT), eq(RESTAURANT), anyCollection()))
            .thenAnswer(call -> call.<java.util.Collection<UUID>>getArgument(2).contains(A1));
        when(branches.existsByTenantIdAndRestaurantIdAndIdIn(eq(TENANT), eq(OTHER_RESTAURANT), anyCollection()))
            .thenAnswer(call -> call.<java.util.Collection<UUID>>getArgument(2).contains(A2));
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

    // ------------------------------------------------------- requireBranchRef

    private void withBranchScopes() {
        when(branches.findScope(TENANT, A1)).thenReturn(Optional.of(new BranchScope(A1, RESTAURANT, BranchStatus.ACTIVE)));
        when(branches.findScope(TENANT, A2))
            .thenReturn(Optional.of(new BranchScope(A2, OTHER_RESTAURANT, BranchStatus.INACTIVE)));
        when(branches.findScope(TENANT, OTHER_TENANTS_BRANCH)).thenReturn(Optional.empty());
    }

    @Test
    void requireBranchRefReturnsTheRestaurantAndStatusOfAnAssignedBranch() {
        withContext(TenantRole.KITCHEN_STAFF, false, Set.of(A1));
        withBranchScopes();

        assertThat(access.requireBranchRef(A1)).isEqualTo(new BranchRef(A1, RESTAURANT, true));
    }

    @Test
    void requireBranchRefReturnsAnInactiveBranchWithActiveFalse() {
        withContext(TenantRole.OWNER, true, Set.of());
        withBranchScopes();

        assertThat(access.requireBranchRef(A2)).isEqualTo(new BranchRef(A2, OTHER_RESTAURANT, false));
    }

    @Test
    void requireBranchRefRejectsAnUnassignedBranchWith403_BR004() {
        withContext(TenantRole.CASHIER, false, Set.of(A1));
        withBranchScopes();

        assertThatThrownBy(() -> access.requireBranchRef(A2))
            .isInstanceOf(BranchForbiddenException.class)
            .extracting("code").isEqualTo("BRANCH_FORBIDDEN");
    }

    @Test
    void requireBranchRefRejectsAnotherTenantsBranchWith404NeverForbidden_FR007() {
        withContext(TenantRole.CASHIER, false, Set.of(A1));
        withBranchScopes();

        assertThatThrownBy(() -> access.requireBranchRef(OTHER_TENANTS_BRANCH))
            .isInstanceOf(BranchNotFoundException.class)
            .extracting("code").isEqualTo("BRANCH_NOT_FOUND");
    }

    @Test
    void requireBranchRefWithNullIs404WithoutAQueryAndUsesTheContextTenantOnly() {
        withContext(TenantRole.OWNER, true, Set.of());
        withBranchScopes();

        assertThatThrownBy(() -> access.requireBranchRef(null)).isInstanceOf(BranchNotFoundException.class);
        verify(branches, never()).findScope(any(), any());

        access.requireBranchRef(A1);
        verify(branches).findScope(TENANT, A1);
    }

    // ------------------------------------------------------ requireRestaurant (D3)

    @Test
    void requireRestaurantPassesForOwnerAndAllBranchesMembersWithoutABranchQuery() {
        withContext(TenantRole.OWNER, true, Set.of());
        assertThatCode(() -> access.requireRestaurant(RESTAURANT)).doesNotThrowAnyException();

        withContext(TenantRole.MANAGER, true, Set.of());
        assertThatCode(() -> access.requireRestaurant(OTHER_RESTAURANT)).doesNotThrowAnyException();

        verify(branches, never()).existsByTenantIdAndRestaurantIdAndIdIn(any(), any(), any());
    }

    @Test
    void requireRestaurantPassesForAManagerWithABranchOfTheRestaurant() {
        withContext(TenantRole.MANAGER, false, Set.of(A1));

        assertThatCode(() -> access.requireRestaurant(RESTAURANT)).doesNotThrowAnyException();
    }

    @Test
    void requireRestaurantRejectsAManagerOfAnotherRestaurantWith403_D3() {
        withContext(TenantRole.MANAGER, false, Set.of(A2));

        assertThatThrownBy(() -> access.requireRestaurant(RESTAURANT))
            .isInstanceOf(RestaurantForbiddenException.class)
            .extracting("code").isEqualTo("RESTAURANT_FORBIDDEN");
    }

    @Test
    void requireRestaurantRejectsARestrictedMemberWithoutBranchesWith403() {
        withContext(TenantRole.MANAGER, false, Set.of());

        assertThatThrownBy(() -> access.requireRestaurant(RESTAURANT)).isInstanceOf(RestaurantForbiddenException.class);
        verify(branches, never()).existsByTenantIdAndRestaurantIdAndIdIn(any(), any(), any());
    }

    @Test
    void requireRestaurantRejectsAnotherTenantsRestaurantWith404NeverForbidden_FR007() {
        withContext(TenantRole.MANAGER, false, Set.of(A1));
        assertThatThrownBy(() -> access.requireRestaurant(UUID.randomUUID()))
            .isInstanceOf(RestaurantNotFoundException.class)
            .extracting("code").isEqualTo("RESTAURANT_NOT_FOUND");

        withContext(TenantRole.OWNER, true, Set.of());
        assertThatThrownBy(() -> access.requireRestaurant(null)).isInstanceOf(RestaurantNotFoundException.class);
        verify(restaurants, never()).existsByTenantIdAndId(TENANT, null);
    }

    @Test
    void restaurantChecksUseTheContextTenantAndTheCallersBranchesOnly() {
        withContext(TenantRole.MANAGER, false, Set.of(A1));

        access.requireRestaurant(RESTAURANT);

        verify(restaurants).existsByTenantIdAndId(TENANT, RESTAURANT);
        verify(branches).existsByTenantIdAndRestaurantIdAndIdIn(TENANT, RESTAURANT, Set.of(A1));
    }
}
