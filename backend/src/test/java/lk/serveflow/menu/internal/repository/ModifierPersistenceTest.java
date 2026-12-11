package lk.serveflow.menu.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.menu.internal.model.ItemModifierGroup;
import lk.serveflow.menu.internal.model.MenuCategory;
import lk.serveflow.menu.internal.model.MenuItem;
import lk.serveflow.menu.internal.model.ModifierGroup;
import lk.serveflow.menu.internal.model.ModifierOption;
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
 * Mapping of {@code modifier_groups}, {@code modifier_options} and {@code item_modifier_groups} against the
 * Flyway schema (ddl-auto: validate), scoping of the finders (BR-001, BR-005), and what the database
 * itself refuses even if the service checks are bypassed (BR-005, BR-030, SRS 8.3). One rejected statement
 * per test (CONTRIBUTING: constraint tests).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ModifierPersistenceTest {

    @Autowired
    ModifierGroupRepository groups;

    @Autowired
    ModifierOptionRepository options;

    @Autowired
    ItemModifierGroupRepository assignments;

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

    private MenuItem item(UUID tenantId, UUID restaurantId) {
        MenuCategory category = categories.save(new MenuCategory(tenantId, restaurantId, "C", 1));
        return items.save(new MenuItem(tenantId, restaurantId, category.getId(), "I", BigDecimal.TEN, 1));
    }

    private static void assertViolates(Runnable action, String constraint) {
        assertThatThrownBy(action::run)
            .isInstanceOf(DataIntegrityViolationException.class)
            .satisfies(ex -> assertThat(ConstraintViolations.isViolationOf(ex, constraint)).isTrue());
    }

    // --------------------------------------------------------------- mapping

    @Test
    void groupOptionAndAssignmentRoundTripEveryMappedField() {
        ModifierGroup group = new ModifierGroup(tenantA, restaurantA, "Size", 1, 2);
        group.setActive(false);
        groups.saveAndFlush(group);
        ModifierOption option = new ModifierOption(tenantA, group.getId(), "Large", new BigDecimal("250"), 3);
        option.setActive(false);
        options.save(option);
        MenuItem item = item(tenantA, restaurantA);
        assignments.saveAll(List.of(new ItemModifierGroup(tenantA, restaurantA, item.getId(), group.getId(), 4)));
        assignments.flush();
        em.clear();

        ModifierGroup g = groups.findByTenantIdAndRestaurantIdAndId(tenantA, restaurantA, group.getId()).orElseThrow();
        assertThat(g.getName()).isEqualTo("Size");
        assertThat(g.getMinSelections()).isEqualTo(1);
        assertThat(g.getMaxSelections()).isEqualTo(2);
        assertThat(g.isActive()).isFalse();
        assertThat(g.getCreatedAt()).isNotNull();
        assertThat(g.getUpdatedAt()).isNotNull();

        ModifierOption o = options.findByGroups(tenantA, List.of(group.getId())).getFirst();
        assertThat(o.getGroupId()).isEqualTo(group.getId());
        assertThat(o.getName()).isEqualTo("Large");
        assertThat(o.getAdditionalPrice()).isEqualTo(new BigDecimal("250.00"));
        assertThat(o.getDisplayOrder()).isEqualTo(3);
        assertThat(o.isActive()).isFalse();

        assertThat(assignments.findGroupIds(tenantA, restaurantA, item.getId())).containsExactly(group.getId());
        assertThat(assignments.findGroupsOfItems(tenantA, restaurantA, List.of(item.getId())))
            .containsExactly(new AssignedGroup(item.getId(), group.getId(), "Size", false));
        assertThat(assignments.findItemsUsing(tenantA, restaurantA, group.getId()))
            .containsExactly(new ItemRef(item.getId(), "I"));
    }

    @Test
    void optionPriceIsNeverRoundedByTheEntity_ADR06() {
        UUID groupId = groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA, "G", 0, 1)).getId();
        assertThatThrownBy(() -> new ModifierOption(tenantA, groupId, "X", new BigDecimal("1.999"), 1))
            .isInstanceOf(ArithmeticException.class);
        assertThat(new ModifierOption(tenantA, groupId, "X", new BigDecimal("1.5E2"), 1).getAdditionalPrice())
            .isEqualTo(new BigDecimal("150.00"));
    }

    @Test
    void findersAreScopedToTenantAndRestaurant_BR001_BR005() {
        ModifierGroup a = groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA, "b-group", 0, 1));
        ModifierGroup a2 = groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA2, "A2", 0, 1));
        ModifierGroup b = groups.saveAndFlush(new ModifierGroup(tenantB, restaurantB, "B", 0, 1));
        ModifierGroup first = groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA, "A-group", 0, 1));
        ModifierOption option = options.save(new ModifierOption(tenantA, a.getId(), "O", BigDecimal.ONE, 1));
        options.flush();

        assertThat(groups.findAllOrdered(tenantA, restaurantA)).containsExactly(first, a);
        assertThat(groups.findByTenantIdAndRestaurantIdAndId(tenantA, restaurantA, a2.getId())).isEmpty();
        assertThat(groups.findByTenantIdAndRestaurantIdAndId(tenantA, restaurantA, b.getId())).isEmpty();
        assertThat(groups.findByTenantIdAndRestaurantIdAndId(tenantB, restaurantA, a.getId())).isEmpty();
        assertThat(groups.findForUpdate(tenantA, restaurantA2, a.getId())).isEmpty();
        assertThat(groups.findExistingIds(tenantA, restaurantA, Set.of(a.getId(), a2.getId(), b.getId(),
            UUID.randomUUID()))).containsExactly(a.getId());
        assertThat(options.findByGroups(tenantB, List.of(a.getId()))).isEmpty();
        assertThat(options.findForUpdate(tenantA, first.getId(), option.getId())).isEmpty();
        assertThat(options.countActive(tenantA, a.getId())).isEqualTo(1);
        assertThat(options.countActive(tenantB, a.getId())).isZero();
        assertThat(options.maxDisplayOrder(tenantA, a.getId())).isEqualTo(1);
        assertThat(options.maxDisplayOrder(tenantA, first.getId())).isZero();
        assertThat(options.lockIds(tenantA, a.getId())).containsExactly(option.getId());
        assertThat(options.lockIds(tenantB, a.getId())).isEmpty();
    }

    @Test
    void bulkDeleteRemovesOnlyTheItemsAssignments() {
        ModifierGroup group = groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA, "G", 0, 1));
        MenuItem one = item(tenantA, restaurantA);
        MenuItem two = item(tenantA, restaurantA);
        assignments.saveAll(List.of(new ItemModifierGroup(tenantA, restaurantA, one.getId(), group.getId(), 1),
            new ItemModifierGroup(tenantA, restaurantA, two.getId(), group.getId(), 1)));
        assignments.flush();

        assertThat(assignments.deleteByItem(tenantB, restaurantA, one.getId())).isZero();
        assertThat(assignments.deleteByItem(tenantA, restaurantA, one.getId())).isEqualTo(1);

        assertThat(assignments.findGroupIds(tenantA, restaurantA, one.getId())).isEmpty();
        assertThat(assignments.findGroupIds(tenantA, restaurantA, two.getId())).containsExactly(group.getId());
        assertThat(groups.findByTenantIdAndRestaurantIdAndId(tenantA, restaurantA, group.getId())).isPresent();
    }

    // ------------------------------------------------------ database backstops

    /**
     * {@code modifier_options} has no restaurant column: its restaurant is its group's. What the database
     * can refuse is an option whose group belongs to another tenant than the option row says.
     */
    @Test
    void databaseRejectsAnOptionWhoseGroupBelongsToAnotherTenant_ADR01() {
        ModifierGroup other = groups.saveAndFlush(new ModifierGroup(tenantB, restaurantB, "G", 0, 1));
        assertViolates(() -> {
            options.save(new ModifierOption(tenantA, other.getId(), "O", BigDecimal.ONE, 1));
            options.flush();
        }, "fk_modifier_options_group");
    }

    @Test
    void databaseRejectsAnAssignmentWhoseGroupBelongsToAnotherRestaurant_BR005() {
        MenuItem item = item(tenantA, restaurantA);
        ModifierGroup other = groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA2, "G", 0, 1));
        assertViolates(() -> {
            assignments.saveAll(List.of(new ItemModifierGroup(tenantA, restaurantA, item.getId(), other.getId(), 1)));
            assignments.flush();
        }, "fk_item_modifier_groups_group");
    }

    @Test
    void databaseRejectsAnAssignmentWhoseItemBelongsToAnotherRestaurant_BR005() {
        MenuItem other = item(tenantA, restaurantA);
        ModifierGroup group = groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA2, "G", 0, 1));
        assertViolates(() -> {
            assignments.saveAll(List.of(new ItemModifierGroup(tenantA, restaurantA2, other.getId(), group.getId(), 1)));
            assignments.flush();
        }, "fk_item_modifier_groups_item");
    }

    @Test
    void databaseRejectsTheSameGroupTwiceOnOneItem() {
        MenuItem item = item(tenantA, restaurantA);
        ModifierGroup group = groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA, "G", 0, 1));
        assertViolates(() -> {
            assignments.saveAll(List.of(new ItemModifierGroup(tenantA, restaurantA, item.getId(), group.getId(), 1),
                new ItemModifierGroup(tenantA, restaurantA, item.getId(), group.getId(), 2)));
            assignments.flush();
        }, "uq_item_modifier_groups");
    }

    @Test
    void databaseRejectsANegativeMin() {
        assertViolates(() -> groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA, "G", -1, 1)),
            "ck_modifier_groups_selections");
    }

    @Test
    void databaseRejectsAMaxOfZero() {
        assertViolates(() -> groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA, "G", 0, 0)),
            "ck_modifier_groups_selections");
    }

    @Test
    void databaseRejectsMinAboveMax() {
        assertViolates(() -> groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA, "G", 2, 1)),
            "ck_modifier_groups_selections");
    }

    @Test
    void databaseRejectsANegativeOptionPrice() {
        UUID groupId = groups.saveAndFlush(new ModifierGroup(tenantA, restaurantA, "G", 0, 1)).getId();
        assertViolates(() -> {
            options.save(new ModifierOption(tenantA, groupId, "O", new BigDecimal("-1"), 1));
            options.flush();
        }, "ck_modifier_options_price");
    }
}
