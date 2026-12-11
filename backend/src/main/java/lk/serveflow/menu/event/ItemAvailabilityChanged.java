package lk.serveflow.menu.event;

import java.util.Objects;
import java.util.UUID;

/**
 * A menu item was switched available or sold out at one branch (FR-024). Published by the menu module
 * with Spring's {@code ApplicationEventPublisher}, only when the availability really changed, inside the
 * transaction that changed it. Listen with {@code @TransactionalEventListener} (phase {@code AFTER_COMMIT},
 * the default) to receive it only once that transaction has committed, never for a rollback (ADR-04).
 * The {@code notification} module will turn it into the {@code ITEM_AVAILABILITY_CHANGED} WebSocket event
 * (SRS 5.3).
 *
 * <p>Identifiers and the new value only: no price, name or other data. Listeners re-read through REST.
 */
public record ItemAvailabilityChanged(UUID tenantId, UUID branchId, UUID itemId, boolean isAvailable) {

    public ItemAvailabilityChanged {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(branchId, "branchId");
        Objects.requireNonNull(itemId, "itemId");
    }
}
