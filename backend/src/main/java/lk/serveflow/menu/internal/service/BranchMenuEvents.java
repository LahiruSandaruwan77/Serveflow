package lk.serveflow.menu.internal.service;

import lk.serveflow.menu.event.ItemAvailabilityChanged;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publishes the menu module's events (ADR-04). Call it inside the transaction that made the change:
 * listeners using {@code @TransactionalEventListener} (phase {@code AFTER_COMMIT}) then receive the event
 * only after that transaction commits, and never when it rolls back. A separate component so that the
 * commit and rollback behaviour can be tested without an HTTP request.
 */
@Component
class BranchMenuEvents {

    private final ApplicationEventPublisher publisher;

    BranchMenuEvents(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    /** Publish only when the availability really changed (FR-024). */
    void availabilityChanged(ItemAvailabilityChanged event) {
        publisher.publishEvent(event);
    }
}
