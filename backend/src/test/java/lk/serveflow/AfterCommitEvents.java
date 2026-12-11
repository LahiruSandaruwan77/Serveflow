package lk.serveflow;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import lk.serveflow.menu.event.ItemAvailabilityChanged;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Records the public module events a listener receives {@code AFTER_COMMIT} (ADR-04), as a future
 * listener in another module would. Registered by {@link AuthTestConfiguration}, so every test sharing that
 * context can use it without a context of its own; call {@link #clear()} before each test.
 */
public class AfterCommitEvents {

    private final List<ItemAvailabilityChanged> itemAvailabilityChanged = new CopyOnWriteArrayList<>();

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(ItemAvailabilityChanged event) {
        itemAvailabilityChanged.add(event);
    }

    /** The events received after a commit, in order. */
    public List<ItemAvailabilityChanged> itemAvailabilityChanged() {
        return List.copyOf(itemAvailabilityChanged);
    }

    public void clear() {
        itemAvailabilityChanged.clear();
    }
}
