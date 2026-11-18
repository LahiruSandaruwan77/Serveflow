package lk.serveflow.tenancy.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.model.TenantStatus;
import lk.serveflow.tenancy.internal.repository.TenantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The native {@code ON CONFLICT} insert against the real schema (FR-010). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class TenantCreatorPersistenceTest {

    @Autowired
    TenantCreator creator;

    @Autowired
    TenantRepository tenants;

    @Autowired
    EntityManager em;

    @Test
    void reloadedTenantMatchesWhatWasRequested() {
        Instant before = Instant.now().minusSeconds(60);
        Tenant created = creator.create("Gulf Grill", "AED", "Asia/Dubai");
        em.flush();
        em.clear();

        Tenant reloaded = tenants.findById(created.getId()).orElseThrow();

        assertThat(reloaded.getName()).isEqualTo("Gulf Grill");
        assertThat(reloaded.getSlug()).isEqualTo("gulf-grill");
        assertThat(reloaded.getStatus()).isEqualTo(TenantStatus.ACTIVE);
        assertThat(reloaded.getCurrencyCode()).isEqualTo("AED");
        assertThat(reloaded.getTimezone()).isEqualTo("Asia/Dubai");
        assertThat(reloaded.getCreatedAt()).isAfter(before);
        assertThat(reloaded.getUpdatedAt()).isEqualTo(reloaded.getCreatedAt());
        assertThat(created.getSlug()).isEqualTo(reloaded.getSlug());
    }

    @Test
    void takenSlugsGetTheNextFreeSuffix() {
        tenants.save(new Tenant("Gulf Grill", "gulf-grill"));
        tenants.save(new Tenant("Gulf Grill", "gulf-grill-2"));
        tenants.save(new Tenant("Gulf Grill", "gulf-grill-4"));
        em.flush();

        assertThat(creator.create("Gulf Grill", "LKR", "Asia/Colombo").getSlug()).isEqualTo("gulf-grill-3");
        assertThat(creator.create("Gulf Grill", "LKR", "Asia/Colombo").getSlug()).isEqualTo("gulf-grill-5");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void requiresTheCallersTransaction() {
        assertThatThrownBy(() -> creator.create("No Tx", "LKR", "Asia/Colombo"))
            .isInstanceOf(IllegalTransactionStateException.class);
    }
}
