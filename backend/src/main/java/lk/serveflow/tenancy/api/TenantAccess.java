package lk.serveflow.tenancy.api;

import java.util.UUID;

import lk.serveflow.shared.exception.ForbiddenException;

/**
 * Role and branch checks for tenant-scoped endpoints (FR-004–FR-007, BR-004, SRS 2.5). Every
 * module calls this from its services; the checks use only the {@link TenantContext} resolved from
 * the request path and the database, never ids from the request body.
 *
 * <p>Only usable while handling a {@code /api/v1/tenants/{tenantId}/**} request.
 */
public interface TenantAccess {

    /**
     * The caller's tenant context.
     *
     * @throws IllegalStateException outside a {@code /api/v1/tenants/{tenantId}/**} request
     */
    TenantContext current();

    /**
     * Returns the context if the caller's role is one of {@code allowed}.
     *
     * @throws ForbiddenException 403 {@code FORBIDDEN} otherwise
     */
    TenantContext requireRole(TenantRole... allowed);

    /**
     * Checks that {@code branchId} is a branch of the current tenant that the caller may use. OWNER
     * and all-branches memberships pass for every branch of the tenant (BR-004).
     *
     * @throws BranchNotFoundException  404 {@code BRANCH_NOT_FOUND} if the branch does not exist or
     *                                  belongs to another tenant (the two are not distinguished, FR-007)
     * @throws BranchForbiddenException 403 {@code BRANCH_FORBIDDEN} if it is a branch of this tenant
     *                                  that the caller is not assigned to
     */
    void requireBranch(UUID branchId);

    /**
     * The same checks as {@link #requireBranch}, in the same order, and then the branch's restaurant and
     * status, read in the same query, so a module can scope its own data to the branch's restaurant
     * (e.g. BR-006) without reading tenancy's tables. An INACTIVE branch passes the checks; its
     * {@link BranchRef#active()} is {@code false}. Does not check the role; call {@link #requireRole}
     * first where the operation needs one.
     *
     * @throws BranchNotFoundException  404 {@code BRANCH_NOT_FOUND} if the branch does not exist or
     *                                  belongs to another tenant (the two are not distinguished, FR-007)
     * @throws BranchForbiddenException 403 {@code BRANCH_FORBIDDEN} if it is a branch of this tenant
     *                                  that the caller is not assigned to
     */
    BranchRef requireBranchRef(UUID branchId);

    /**
     * Checks that {@code restaurantId} is a restaurant of the current tenant that the caller may work on
     * (decision D3, used for restaurant-level resources such as the menu, FR-020–FR-023). OWNER and
     * all-branches memberships pass for every restaurant of the tenant; a branch-restricted membership
     * passes if it is assigned to at least one branch of the restaurant, whatever the branch's status.
     * The restaurant's own status is not checked: an INACTIVE restaurant can still be read and edited
     * (ADR-12). Does not check the role; call {@link #requireRole} first.
     *
     * @throws RestaurantNotFoundException  404 {@code RESTAURANT_NOT_FOUND} if the restaurant does not
     *                                      exist or belongs to another tenant (not distinguished, FR-007)
     * @throws RestaurantForbiddenException 403 {@code RESTAURANT_FORBIDDEN} if it is a restaurant of this
     *                                      tenant and none of the caller's branches belongs to it
     */
    void requireRestaurant(UUID restaurantId);
}
