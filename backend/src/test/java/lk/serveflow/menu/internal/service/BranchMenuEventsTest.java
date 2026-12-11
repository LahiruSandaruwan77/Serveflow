package lk.serveflow.menu.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.UUID;

import lk.serveflow.AfterCommitEvents;
import lk.serveflow.AuthIntegrationTest;
import lk.serveflow.menu.event.ItemAvailabilityChanged;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * {@link ItemAvailabilityChanged} reaches an {@code AFTER_COMMIT} listener only when the transaction that
 * published it commits (ADR-04, FR-024, issue #35). Shares the integration-test context, whose
 * {@link AfterCommitEvents} plays the listener of a future module.
 */
class BranchMenuEventsTest extends AuthIntegrationTest {

    @Autowired
    BranchMenuEvents publisher;

    @Autowired
    TransactionTemplate transactions;

    @Autowired
    AfterCommitEvents events;

    private final ItemAvailabilityChanged event =
        new ItemAvailabilityChanged(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), false);

    @BeforeEach
    void clearEvents() {
        events.clear();
    }

    @Test
    void aCommittedTransactionDeliversTheEventOnce() {
        transactions.executeWithoutResult(status -> {
            publisher.availabilityChanged(event);
            assertThat(events.itemAvailabilityChanged()).isEmpty();   // not before the commit
        });

        assertThat(events.itemAvailabilityChanged()).containsExactly(event);
    }

    @Test
    void aRolledBackTransactionDeliversNothing() {
        assertThatThrownBy(() -> transactions.executeWithoutResult(status -> {
            publisher.availabilityChanged(event);
            throw new IllegalStateException("simulated failure after the change");
        })).isInstanceOf(IllegalStateException.class);

        transactions.executeWithoutResult(status -> {
            publisher.availabilityChanged(event);
            status.setRollbackOnly();
        });

        assertThat(events.itemAvailabilityChanged()).isEmpty();
    }

    @Test
    void theEventCarriesOnlyTheFourIdentifyingFields() {
        assertThat(Arrays.stream(ItemAvailabilityChanged.class.getRecordComponents()).map(RecordComponent::getName))
            .containsExactly("tenantId", "branchId", "itemId", "isAvailable");
    }
}
