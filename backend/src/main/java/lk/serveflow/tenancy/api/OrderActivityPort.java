package lk.serveflow.tenancy.api;

import java.util.UUID;

/**
 * What the tenancy module needs to know about orders without reading the orders table (FR-072,
 * issue #29). Implemented by the ordering module; until it exists (M3), tenancy registers a default
 * that answers {@code false} for both questions. That default is {@code @ConditionalOnMissingBean},
 * so a {@code @Component} implementing this interface replaces it.
 *
 * <p>Both methods take the tenant id from the caller's {@link TenantContext}, never from request input.
 */
public interface OrderActivityPort {

    /** Whether the tenant has any order at all, whatever its status. Locks the currency (FR-072). */
    boolean tenantHasOrders(UUID tenantId);

    /**
     * Whether the branch has orders that are not yet {@code COMPLETED} or {@code CANCELLED}. A branch
     * with open orders cannot be set {@code INACTIVE}.
     */
    boolean branchHasOpenOrders(UUID tenantId, UUID branchId);
}
