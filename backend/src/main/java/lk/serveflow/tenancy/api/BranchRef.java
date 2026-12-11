package lk.serveflow.tenancy.api;

import java.util.Objects;
import java.util.UUID;

/**
 * What another module may know about a branch of the caller's tenant without reading tenancy's tables,
 * returned by {@link TenantAccess#requireBranchRef} after the branch checks. The menu module uses
 * {@code restaurantId} so a branch can configure only items of its own restaurant (BR-006).
 *
 * @param active whether the branch's status is {@code ACTIVE}; an inactive branch is still returned
 */
public record BranchRef(UUID id, UUID restaurantId, boolean active) {

    public BranchRef {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(restaurantId, "restaurantId");
    }
}
