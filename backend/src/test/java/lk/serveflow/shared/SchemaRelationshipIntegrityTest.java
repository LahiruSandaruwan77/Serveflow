package lk.serveflow.shared;

import static org.assertj.core.api.Assertions.assertThatCode;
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
 * Database-level guarantees added in V2 (SRS 8.3, BR-023, BR-030).
 * These hold even if service code is bypassed or buggy. Service-level rules
 * (modifier assignment, min/max, refund limits) are tested in their modules.
 *
 * <p>Each test makes at most one statement that the database rejects. In PostgreSQL a failed
 * statement aborts the surrounding transaction (SQLSTATE 25P02), so a second invalid insert in
 * the same {@code @Transactional} test would fail for the wrong reason.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class SchemaRelationshipIntegrityTest {

    @Autowired
    JdbcTemplate jdbc;

    UUID tenant = UUID.randomUUID();
    UUID user = UUID.randomUUID();
    UUID burgerHouse = UUID.randomUUID();
    UUID pizzaPalace = UUID.randomUUID();
    UUID branch = UUID.randomUUID();
    UUID burger = UUID.randomUUID();
    UUID pizza = UUID.randomUUID();
    UUID sizeGroup = UUID.randomUUID();
    UUID large = UUID.randomUUID();
    UUID crustGroup = UUID.randomUUID();
    UUID thin = UUID.randomUUID();
    UUID order1 = UUID.randomUUID();
    UUID order2 = UUID.randomUUID();
    UUID orderItem = UUID.randomUUID();
    UUID paymentOnOrder2 = UUID.randomUUID();

    @BeforeEach
    void seed() {
        jdbc.update("INSERT INTO tenants (id, name, slug) VALUES (?, 'A', 'tenant-a')", tenant);
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name) VALUES (?, 'c@a.lk', 'x', 'Cashier')", user);
        restaurant(burgerHouse, "Burger House");
        restaurant(pizzaPalace, "Pizza Palace");
        jdbc.update("""
            INSERT INTO branches (id, tenant_id, restaurant_id, name, code, timezone)
            VALUES (?, ?, ?, 'Colombo', 'CMB', 'Asia/Colombo')""", branch, tenant, burgerHouse);
        item(burger, burgerHouse, "Burger");
        item(pizza, pizzaPalace, "Pizza");
        modifier(sizeGroup, large, burgerHouse, "Size", "Large");
        modifier(crustGroup, thin, pizzaPalace, "Crust", "Thin");
        order(order1, "261115-001");
        order(order2, "261115-002");
        jdbc.update("""
            INSERT INTO order_items (id, tenant_id, restaurant_id, order_id, menu_item_id, item_name, unit_price, quantity, line_total)
            VALUES (?, ?, ?, ?, ?, 'Burger', 1000, 1, 1000)""", orderItem, tenant, burgerHouse, order1, burger);
        jdbc.update("""
            INSERT INTO payments (id, tenant_id, branch_id, order_id, method, amount, recorded_by)
            VALUES (?, ?, ?, ?, 'CARD', 1000, ?)""", paymentOnOrder2, tenant, branch, order2, user);
    }

    @Test
    void orderCannotContainAnotherRestaurantsItem() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO order_items (tenant_id, restaurant_id, order_id, menu_item_id, item_name, unit_price, quantity, line_total)
                VALUES (?, ?, ?, ?, 'Pizza', 2000, 1, 2000)""", tenant, burgerHouse, order1, pizza))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void orderItemCannotLieAboutItsRestaurant() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO order_items (tenant_id, restaurant_id, order_id, menu_item_id, item_name, unit_price, quantity, line_total)
                VALUES (?, ?, ?, ?, 'Pizza', 2000, 1, 2000)""", tenant, pizzaPalace, order1, pizza))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void refundCannotReferenceAnotherOrdersPayment() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO payments (tenant_id, branch_id, order_id, payment_type, method, amount, refunded_payment_id, recorded_by)
                VALUES (?, ?, ?, 'REFUND', 'CARD', 100, ?, ?)""", tenant, branch, order1, paymentOnOrder2, user))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void modifierFromOwnRestaurantGroupIsAccepted() {
        assertThatCode(() -> selectModifier(sizeGroup, large)).doesNotThrowAnyException();
    }

    @Test
    void modifierFromAnotherRestaurantIsRejected() {
        assertThatThrownBy(() -> selectModifier(crustGroup, thin))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void modifierOptionPairedWithWrongGroupIsRejected() {
        assertThatThrownBy(() -> selectModifier(sizeGroup, thin))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameOptionCannotBeSelectedTwice() {
        selectModifier(sizeGroup, large);
        assertThatThrownBy(() -> selectModifier(sizeGroup, large))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void selectModifier(UUID group, UUID option) {
        jdbc.update("""
            INSERT INTO order_item_modifiers
                (tenant_id, restaurant_id, order_item_id, modifier_group_id, modifier_option_id, group_name, option_name, additional_price)
            VALUES (?, ?, ?, ?, ?, 'g', 'o', 0)""", tenant, burgerHouse, orderItem, group, option);
    }

    private void restaurant(UUID id, String name) {
        jdbc.update("INSERT INTO restaurants (id, tenant_id, name) VALUES (?, ?, ?)", id, tenant, name);
    }

    private void item(UUID id, UUID restaurant, String name) {
        UUID category = UUID.randomUUID();
        jdbc.update("INSERT INTO menu_categories (id, tenant_id, restaurant_id, name) VALUES (?, ?, ?, 'Main')",
            category, tenant, restaurant);
        jdbc.update("""
            INSERT INTO menu_items (id, tenant_id, restaurant_id, category_id, name, base_price)
            VALUES (?, ?, ?, ?, ?, 1000)""", id, tenant, restaurant, category, name);
    }

    private void modifier(UUID group, UUID option, UUID restaurant, String groupName, String optionName) {
        jdbc.update("INSERT INTO modifier_groups (id, tenant_id, restaurant_id, name) VALUES (?, ?, ?, ?)",
            group, tenant, restaurant, groupName);
        jdbc.update("INSERT INTO modifier_options (id, tenant_id, modifier_group_id, name) VALUES (?, ?, ?, ?)",
            option, tenant, group, optionName);
    }

    private void order(UUID id, String number) {
        jdbc.update("""
            INSERT INTO orders (id, tenant_id, restaurant_id, branch_id, created_by, order_number, business_date,
                                order_type, source, status, subtotal, service_charge_rate, tax_rate, total_amount, public_token)
            VALUES (?, ?, ?, ?, ?, ?, DATE '2026-11-15', 'TAKEAWAY', 'POS', 'ACCEPTED', 1000, 0, 0, 1000, ?)""",
            id, tenant, burgerHouse, branch, user, number, "pub-" + id);
    }
}
