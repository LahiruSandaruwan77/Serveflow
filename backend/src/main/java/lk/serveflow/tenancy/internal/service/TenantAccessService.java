package lk.serveflow.tenancy.internal.service;

import java.util.UUID;

import lk.serveflow.shared.exception.ForbiddenException;
import lk.serveflow.tenancy.api.BranchForbiddenException;
import lk.serveflow.tenancy.api.BranchNotFoundException;
import lk.serveflow.tenancy.api.BranchRef;
import lk.serveflow.tenancy.api.RestaurantForbiddenException;
import lk.serveflow.tenancy.api.RestaurantNotFoundException;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.model.BranchStatus;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import lk.serveflow.tenancy.internal.repository.BranchScope;
import lk.serveflow.tenancy.internal.repository.RestaurantRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Reads the {@link TenantContext} that {@code TenantContextInterceptor} stored on the current
 * request, and performs the role, branch and restaurant checks of {@link TenantAccess}.
 */
@Service
public class TenantAccessService implements TenantAccess {

    /** Request attribute holding the resolved {@link TenantContext}. */
    public static final String CONTEXT_ATTRIBUTE = TenantAccessService.class.getName() + ".context";

    private final BranchRepository branches;
    private final RestaurantRepository restaurants;

    TenantAccessService(BranchRepository branches, RestaurantRepository restaurants) {
        this.branches = branches;
        this.restaurants = restaurants;
    }

    @Override
    public TenantContext current() {
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        Object context = request == null
            ? null
            : request.getAttribute(CONTEXT_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (context instanceof TenantContext tenantContext) {
            return tenantContext;
        }
        throw new IllegalStateException("No tenant context: not a /api/v1/tenants/{tenantId}/** request");
    }

    @Override
    public TenantContext requireRole(TenantRole... allowed) {
        TenantContext context = current();
        if (!context.hasRole(allowed)) {
            throw new ForbiddenException();
        }
        return context;
    }

    @Override
    public void requireBranch(UUID branchId) {
        check(current(), branchId);
    }

    /** Existence in the tenant first, so another tenant's branch is a 404, never a 403 (FR-007). */
    void check(TenantContext context, UUID branchId) {
        if (branchId == null || !branches.existsByTenantIdAndId(context.tenantId(), branchId)) {
            throw new BranchNotFoundException();
        }
        if (!context.canAccessBranch(branchId)) {
            throw new BranchForbiddenException();
        }
    }

    /**
     * As {@link #check}, from one projection query that also gives the restaurant and status: existence in
     * the tenant first (404, FR-007), then the caller's branches (403, BR-004).
     */
    @Override
    public BranchRef requireBranchRef(UUID branchId) {
        TenantContext context = current();
        BranchScope branch = branchId == null ? null
            : branches.findScope(context.tenantId(), branchId).orElse(null);
        if (branch == null) {
            throw new BranchNotFoundException();
        }
        if (!context.canAccessBranch(branchId)) {
            throw new BranchForbiddenException();
        }
        return new BranchRef(branch.id(), branch.restaurantId(), branch.status() == BranchStatus.ACTIVE);
    }

    /**
     * Existence in the tenant first, so another tenant's restaurant is a 404, never a 403 (FR-007).
     * Then decision D3: all branches, or at least one assigned branch of this restaurant.
     */
    @Override
    public void requireRestaurant(UUID restaurantId) {
        TenantContext context = current();
        if (restaurantId == null || !restaurants.existsByTenantIdAndId(context.tenantId(), restaurantId)) {
            throw new RestaurantNotFoundException();
        }
        if (context.allBranches()) {
            return;
        }
        if (context.branchIds().isEmpty() || !branches.existsByTenantIdAndRestaurantIdAndIdIn(
                context.tenantId(), restaurantId, context.branchIds())) {
            throw new RestaurantForbiddenException();
        }
    }
}
