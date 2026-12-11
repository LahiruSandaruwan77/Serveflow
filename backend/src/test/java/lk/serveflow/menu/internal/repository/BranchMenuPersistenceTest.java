package lk.serveflow.menu.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.menu.internal.model.BranchMenuItem;
import lk.serveflow.menu.internal.repository.BranchMenuSearch.BranchMenuFilter;
import lk.serveflow.menu.internal.repository.BranchMenuSearch.BranchMenuOrder;
import lk.serveflow.shared.persistence.ConstraintViolations;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mapping of {@code branch_menu_items} against the Flyway schema (ddl-auto: validate), tenant scoping of
 * the finders, insert-if-absent, and the database backstops for BR-006: a branch and an item of different
 * restaurants, a second row for one branch and item, a negative override. One rejected statement per test
 * (CONTRIBUTING: constraint tests).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class BranchMenuPersistenceTest {

    @Autowired
    BranchMenuItemRepository rows;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager em;

    UUID tenantA;
    UUID tenantB;
    UUID restaurantA;
    UUID restaurantA2;
    UUID branchA1;
    UUID branchA3;
    UUID itemA;
    UUID itemA2;

    @BeforeEach
    void seed() {
        tenantA = tenant("tenant-a");
        tenantB = tenant("tenant-b");
        restaurantA = restaurant(tenantA);
        restaurantA2 = restaurant(tenantA);
        branchA1 = branch(tenantA, restaurantA, "A1");
        branchA3 = branch(tenantA, restaurantA2, "A3");
        itemA = item(tenantA, restaurantA);
        itemA2 = item(tenantA, restaurantA2);
    }

    private UUID tenant(String slug) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into tenants (id, name, slug, status, currency_code, timezone) "
            + "values (?, ?, ?, 'ACTIVE', 'LKR', 'Asia/Colombo')", id, slug, slug);
        return id;
    }

    private UUID restaurant(UUID tenantId) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into restaurants (id, tenant_id, name) values (?, ?, 'R')", id, tenantId);
        return id;
    }

    private UUID branch(UUID tenantId, UUID restaurantId, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into branches (id, tenant_id, restaurant_id, name, code, timezone) "
            + "values (?, ?, ?, ?, ?, 'Asia/Colombo')", id, tenantId, restaurantId, code, code);
        return id;
    }

    private UUID item(UUID tenantId, UUID restaurantId) {
        UUID category = UUID.randomUUID();
        jdbc.update("insert into menu_categories (id, tenant_id, restaurant_id, name) values (?, ?, ?, 'C')", category,
            tenantId, restaurantId);
        UUID id = UUID.randomUUID();
        jdbc.update("insert into menu_items (id, tenant_id, restaurant_id, category_id, name, base_price) "
            + "values (?, ?, ?, ?, 'I', 100)", id, tenantId, restaurantId, category);
        return id;
    }

    @Test
    void rowRoundTripsEveryMappedField() {
        BranchMenuItem row = new BranchMenuItem(tenantA, restaurantA, branchA1, itemA);
        row.setPriceOverride(new BigDecimal("1600"));
        row.setAvailable(false);
        rows.saveAndFlush(row);
        em.clear();

        BranchMenuItem reloaded = rows.findForUpdate(tenantA, branchA1, itemA).orElseThrow();
        assertThat(reloaded.getTenantId()).isEqualTo(tenantA);
        assertThat(reloaded.getRestaurantId()).isEqualTo(restaurantA);
        assertThat(reloaded.getBranchId()).isEqualTo(branchA1);
        assertThat(reloaded.getMenuItemId()).isEqualTo(itemA);
        // numeric(12,2) comes back with scale 2.
        assertThat(reloaded.getPriceOverride()).isEqualTo(new BigDecimal("1600.00"));
        assertThat(reloaded.isAvailable()).isFalse();
        assertThat(reloaded.getUpdatedAt()).isNotNull();
        assertThat(rows.findForUpdate(tenantB, branchA1, itemA)).isEmpty();
    }

    @Test
    void theOverrideIsNeverRoundedByTheEntity_ADR06() {
        BranchMenuItem row = new BranchMenuItem(tenantA, restaurantA, branchA1, itemA);
        assertThatThrownBy(() -> row.setPriceOverride(new BigDecimal("10.999"))).isInstanceOf(ArithmeticException.class);
        row.setPriceOverride(null);
        assertThat(row.getPriceOverride()).isNull();
        assertThat(row.isAvailable()).isTrue();
    }

    @Test
    void insertIfAbsentInsertsTheDefaultsOnceAndThenDoesNothing() {
        assertThat(rows.insertIfAbsent(UUID.randomUUID(), tenantA, restaurantA, branchA1, itemA)).isEqualTo(1);
        assertThat(rows.insertIfAbsent(UUID.randomUUID(), tenantA, restaurantA, branchA1, itemA)).isZero();

        BranchMenuItem row = rows.findForUpdate(tenantA, branchA1, itemA).orElseThrow();
        assertThat(row.getPriceOverride()).isNull();
        assertThat(row.isAvailable()).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from branch_menu_items", Integer.class)).isEqualTo(1);
    }

    @Test
    void searchAndFindRowAreScopedToTenantRestaurantAndBranch() {
        rows.saveAndFlush(new BranchMenuItem(tenantA, restaurantA, branchA1, itemA));

        assertThat(rows.search(tenantA, restaurantA, branchA1, BranchMenuFilter.none(), BranchMenuOrder.MENU, 0, 10)
            .rows()).extracting(BranchMenuRow::itemId).containsExactly(itemA);
        assertThat(rows.search(tenantB, restaurantA, branchA1, BranchMenuFilter.none(), BranchMenuOrder.MENU, 0, 10)
            .total()).isZero();
        assertThat(rows.findRow(tenantA, restaurantA, branchA1, itemA)).get()
            .satisfies(row -> assertThat(row.available()).isTrue());
        assertThat(rows.findRow(tenantA, restaurantA, branchA3, itemA)).get()
            .satisfies(row -> assertThat(row.available()).isNull());   // no row at A3
        assertThat(rows.findRow(tenantA, restaurantA, branchA1, itemA2)).isEmpty();
        assertThat(rows.findRow(tenantB, restaurantA, branchA1, itemA)).isEmpty();
    }

    /** BR-006: a branch of another restaurant than the row's is refused by the database. */
    @Test
    void databaseRejectsABranchOfAnotherRestaurant_BR006() {
        assertThatThrownBy(() -> rows.saveAndFlush(new BranchMenuItem(tenantA, restaurantA, branchA3, itemA)))
            .isInstanceOf(DataIntegrityViolationException.class)
            .satisfies(ex -> assertThat(ConstraintViolations.isViolationOf(ex, "fk_branch_menu_items_branch")).isTrue());
    }

    /** BR-006: an item of another restaurant than the row's is refused by the database. */
    @Test
    void databaseRejectsAnItemOfAnotherRestaurant_BR006() {
        assertThatThrownBy(() -> rows.saveAndFlush(new BranchMenuItem(tenantA, restaurantA, branchA1, itemA2)))
            .isInstanceOf(DataIntegrityViolationException.class)
            .satisfies(ex -> assertThat(ConstraintViolations.isViolationOf(ex, "fk_branch_menu_items_item")).isTrue());
    }

    @Test
    void databaseRejectsASecondRowForTheSameBranchAndItem() {
        rows.saveAndFlush(new BranchMenuItem(tenantA, restaurantA, branchA1, itemA));

        assertThatThrownBy(() -> rows.saveAndFlush(new BranchMenuItem(tenantA, restaurantA, branchA1, itemA)))
            .isInstanceOf(DataIntegrityViolationException.class)
            .satisfies(ex -> assertThat(ConstraintViolations.isViolationOf(ex, "uq_branch_menu_items")).isTrue());
    }

    @Test
    void databaseRejectsANegativeOverride() {
        BranchMenuItem row = new BranchMenuItem(tenantA, restaurantA, branchA1, itemA);
        row.setPriceOverride(new BigDecimal("-0.01"));

        assertThatThrownBy(() -> rows.saveAndFlush(row))
            .isInstanceOf(DataIntegrityViolationException.class)
            .satisfies(ex -> assertThat(ConstraintViolations.isViolationOf(ex, "ck_branch_menu_items_price")).isTrue());
    }
}
