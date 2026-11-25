package lk.serveflow.tenancy.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.temporal.ChronoUnit;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.model.TenantStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/** Mapping of {@code tenants} against the Flyway schema (ddl-auto: validate). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class TenantPersistenceTest {

    @Autowired
    TenantRepository tenants;

    @Autowired
    EntityManager em;

    @Test
    void newTenantGetsSchemaDefaults() {
        Tenant tenant = tenants.save(new Tenant("Lanka Bites", "lanka-bites"));
        em.flush();
        em.clear();

        Tenant reloaded = tenants.findById(tenant.getId()).orElseThrow();

        assertThat(reloaded).isNotSameAs(tenant).isEqualTo(tenant);
        assertThat(reloaded.getName()).isEqualTo("Lanka Bites");
        assertThat(reloaded.getSlug()).isEqualTo("lanka-bites");
        assertThat(reloaded.getStatus()).isEqualTo(TenantStatus.ACTIVE);
        assertThat(reloaded.getCurrencyCode()).isEqualTo("LKR");
        assertThat(reloaded.getTimezone()).isEqualTo("Asia/Colombo");
        assertThat(reloaded.getCreatedAt()).isCloseTo(tenant.getCreatedAt(), within(1, ChronoUnit.MICROS));
        assertThat(reloaded.getUpdatedAt()).isCloseTo(tenant.getUpdatedAt(), within(1, ChronoUnit.MICROS));
    }

    @Test
    void roundTripsNonDefaultValues() {
        Tenant tenant = new Tenant("Gulf Grill", "gulf-grill");
        tenant.setStatus(TenantStatus.SUSPENDED);
        tenant.setCurrencyCode("USD");
        tenant.setTimezone("Asia/Dubai");
        tenants.save(tenant);
        em.flush();
        em.clear();

        Tenant reloaded = tenants.findBySlug("gulf-grill").orElseThrow();

        assertThat(reloaded.getStatus()).isEqualTo(TenantStatus.SUSPENDED);
        assertThat(reloaded.getCurrencyCode()).isEqualTo("USD");
        assertThat(reloaded.getTimezone()).isEqualTo("Asia/Dubai");
        assertThat(tenants.existsBySlug("gulf-grill")).isTrue();
        assertThat(tenants.existsBySlug("no-such-tenant")).isFalse();
    }
}
