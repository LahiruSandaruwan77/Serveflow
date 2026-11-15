package lk.serveflow.shared;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import lk.serveflow.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * BR-001 at the database level: composite (tenant_id, id) foreign keys must reject
 * rows that point at another tenant's data, even if application code has a bug.
 *
 * <p>The API-level isolation suite (every endpoint, cross-tenant and cross-branch)
 * is added alongside each module.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class SchemaTenantIsolationTest {

    @Autowired
    JdbcTemplate jdbc;

    UUID tenantA;
    UUID tenantB;
    UUID restaurantB;

    @BeforeEach
    void seed() {
        tenantA = insertTenant("tenant-a");
        tenantB = insertTenant("tenant-b");
        restaurantB = UUID.randomUUID();
        jdbc.update("INSERT INTO restaurants (id, tenant_id, name) VALUES (?, ?, 'B Restaurant')", restaurantB, tenantB);
    }

    @Test
    void branchCannotReferenceAnotherTenantsRestaurant() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO branches (tenant_id, restaurant_id, name, code, timezone)
                VALUES (?, ?, 'Sneaky', 'SNK', 'Asia/Colombo')""", tenantA, restaurantB))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void ownerMembershipMustCoverAllBranches() {
        UUID user = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name) VALUES (?, 'o@example.lk', 'x', 'Owner')", user);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO tenant_memberships (tenant_id, user_id, role, all_branches)
                VALUES (?, ?, 'OWNER', false)""", tenantA, user))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID insertTenant(String slug) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO tenants (id, name, slug) VALUES (?, ?, ?)", id, slug, slug);
        return id;
    }
}
