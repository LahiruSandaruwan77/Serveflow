package lk.serveflow.menu.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.menu.internal.model.MenuCategory;
import lk.serveflow.menu.internal.model.MenuItem;
import lk.serveflow.menu.internal.repository.MenuItemSearch.ItemFilter;
import lk.serveflow.menu.internal.repository.MenuItemSearch.ItemOrder;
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
 * Mapping of {@code menu_categories} and {@code menu_items} against the Flyway schema (ddl-auto:
 * validate), tenant and restaurant scoping of the finders (BR-001, BR-005), and the database backstop
 * for an item whose category belongs to another restaurant. One rejected statement per test
 * (CONTRIBUTING: constraint tests).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class MenuPersistenceTest {

    @Autowired
    MenuCategoryRepository categories;

    @Autowired
    MenuItemRepository items;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager em;

    UUID tenantA;
    UUID tenantB;
    UUID restaurantA;
    UUID restaurantA2;
    UUID restaurantB;

    @BeforeEach
    void seed() {
        tenantA = tenant("tenant-a");
        tenantB = tenant("tenant-b");
        restaurantA = restaurant(tenantA);
        restaurantA2 = restaurant(tenantA);
        restaurantB = restaurant(tenantB);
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

    @Test
    void categoryAndItemRoundTripEveryMappedField() {
        MenuCategory category = new MenuCategory(tenantA, restaurantA, "Burgers", 3);
        category.setActive(false);
        categories.saveAndFlush(category);
        MenuItem item = new MenuItem(tenantA, restaurantA, category.getId(), "Classic Smash", new BigDecimal("1450"), 2);
        item.setDescription("Two patties");
        item.setImageUrl("https://cdn.example.lk/smash.jpg");
        item.setActive(false);
        items.saveAndFlush(item);
        em.clear();

        MenuCategory c = categories.findByTenantIdAndRestaurantIdAndId(tenantA, restaurantA, category.getId())
            .orElseThrow();
        assertThat(c.getName()).isEqualTo("Burgers");
        assertThat(c.getDisplayOrder()).isEqualTo(3);
        assertThat(c.isActive()).isFalse();
        assertThat(c.getCreatedAt()).isNotNull();
        assertThat(c.getUpdatedAt()).isNotNull();

        MenuItem i = items.findByTenantIdAndRestaurantIdAndId(tenantA, restaurantA, item.getId()).orElseThrow();
        assertThat(i.getCategoryId()).isEqualTo(category.getId());
        assertThat(i.getName()).isEqualTo("Classic Smash");
        assertThat(i.getDescription()).isEqualTo("Two patties");
        // BigDecimal.equals compares the scale: numeric(12,2) comes back with scale 2.
        assertThat(i.getBasePrice()).isEqualTo(new BigDecimal("1450.00"));
        assertThat(i.getImageUrl()).isEqualTo("https://cdn.example.lk/smash.jpg");
        assertThat(i.getDisplayOrder()).isEqualTo(2);
        assertThat(i.isActive()).isFalse();
    }

    @Test
    void priceIsNeverRoundedByTheEntity_ADR06() {
        UUID categoryId = categories.save(new MenuCategory(tenantA, restaurantA, "C", 1)).getId();
        assertThatThrownBy(() -> new MenuItem(tenantA, restaurantA, categoryId, "X", new BigDecimal("10.999"), 1))
            .isInstanceOf(ArithmeticException.class);
        assertThat(new MenuItem(tenantA, restaurantA, categoryId, "X", new BigDecimal("1.5E3"), 1).getBasePrice())
            .isEqualTo(new BigDecimal("1500.00"));
    }

    @Test
    void finderAreScopedToTenantAndRestaurant_BR001_BR005() {
        MenuCategory a = categories.save(new MenuCategory(tenantA, restaurantA, "A", 1));
        MenuCategory a2 = categories.save(new MenuCategory(tenantA, restaurantA2, "A2", 1));
        MenuCategory b = categories.save(new MenuCategory(tenantB, restaurantB, "B", 1));
        MenuItem item = items.save(new MenuItem(tenantA, restaurantA, a.getId(), "I", BigDecimal.TEN, 1));
        em.flush();

        assertThat(categories.findAllOrdered(tenantA, restaurantA)).containsExactly(a);
        assertThat(categories.existsByTenantIdAndRestaurantIdAndId(tenantA, restaurantA, a2.getId())).isFalse();
        assertThat(categories.existsByTenantIdAndRestaurantIdAndId(tenantA, restaurantA, b.getId())).isFalse();
        assertThat(categories.existsByTenantIdAndRestaurantIdAndId(tenantB, restaurantA, a.getId())).isFalse();
        assertThat(categories.lockIds(tenantA, restaurantA)).containsExactly(a.getId());
        assertThat(categories.maxDisplayOrder(tenantA, restaurantA2)).isEqualTo(1);
        assertThat(categories.maxDisplayOrder(tenantB, restaurantA)).isZero();
        assertThat(items.findByTenantIdAndRestaurantIdAndId(tenantA, restaurantA2, item.getId())).isEmpty();
        assertThat(items.findByTenantIdAndRestaurantIdAndId(tenantB, restaurantA, item.getId())).isEmpty();
        assertThat(items.search(tenantB, restaurantA, new ItemFilter(null, null, null), ItemOrder.MENU, 0, 10).total())
            .isZero();
        assertThat(items.search(tenantA, restaurantA, new ItemFilter(null, null, null), ItemOrder.MENU, 0, 10).items())
            .containsExactly(item);
    }

    /** BR-005 backstop: even if the service check is bypassed, the database refuses the pair. */
    @Test
    void databaseRejectsAnItemWhoseCategoryBelongsToAnotherRestaurant_BR005() {
        MenuCategory other = categories.saveAndFlush(new MenuCategory(tenantA, restaurantA2, "Pizzas", 1));

        assertThatThrownBy(() -> items.saveAndFlush(
                new MenuItem(tenantA, restaurantA, other.getId(), "Smash", BigDecimal.TEN, 1)))
            .isInstanceOf(DataIntegrityViolationException.class)
            .satisfies(ex -> assertThat(ConstraintViolations.isViolationOf(ex, "fk_menu_items_category")).isTrue());
    }

    @Test
    void databaseRejectsMovingAnItemToAnotherRestaurantsCategory_BR005() {
        MenuCategory own = categories.saveAndFlush(new MenuCategory(tenantA, restaurantA, "Burgers", 1));
        MenuCategory other = categories.saveAndFlush(new MenuCategory(tenantA, restaurantA2, "Pizzas", 1));
        MenuItem item = items.saveAndFlush(new MenuItem(tenantA, restaurantA, own.getId(), "Smash", BigDecimal.TEN, 1));

        item.setCategoryId(other.getId());
        assertThatThrownBy(() -> items.saveAndFlush(item))
            .isInstanceOf(DataIntegrityViolationException.class)
            .satisfies(ex -> assertThat(ConstraintViolations.isViolationOf(ex, "fk_menu_items_category")).isTrue());
    }

    @Test
    void containsPatternEscapesWildcardsAndTheEscapeCharacter() {
        assertThat(ItemFilter.containsPattern("100%")).isEqualTo("%100!%%");
        assertThat(ItemFilter.containsPattern("A_b")).isEqualTo("%a!_b%");
        assertThat(ItemFilter.containsPattern("x!\\")).isEqualTo("%x!!\\%");
    }
}
