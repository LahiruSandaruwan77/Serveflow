package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.AfterCommitEvents;
import lk.serveflow.menu.event.ItemAvailabilityChanged;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

/**
 * {@code PUT …/branches/{branchId}/menu-items/{itemId}} and {@code …/availability} (FR-024, FR-025,
 * BR-006, BR-009, FR-068, ADR-04, ADR-06, issue #35): creating and updating the branch row, validation,
 * audit entries and the after-commit event.
 */
class BranchMenuWriteTest extends MenuTestSupport {

    @Autowired
    AfterCommitEvents events;

    private UUID classic;

    @BeforeEach
    void seedMenu() {
        UUID burgers = insertCategory(tenantA, restaurantA, "Burgers", 1);
        classic = insertItem(tenantA, restaurantA, burgers, "Classic Smash", "1450.00", 1);
        events.clear();
    }

    private Map<String, Object> row() {
        return jdbc.queryForMap("select * from branch_menu_items where branch_id = ? and menu_item_id = ?", branchA1,
            classic);
    }

    private Timestamp updatedAt() {
        return (Timestamp) row().get("updated_at");
    }

    private void backdateRow() {
        jdbc.update("update branch_menu_items set updated_at = timestamp '2020-01-01 00:00:00' at time zone 'UTC'");
    }

    private List<Map<String, Object>> audit(String action) {
        return jdbc.queryForList("select actor_user_id, entity_type, entity_id, details::text as details "
            + "from audit_logs where action = ? order by created_at", action);
    }

    private static JsonNode details(Map<String, Object> auditRow) {
        return JSON.readTree((String) auditRow.get("details"));
    }

    // ------------------------------------------------------------- writing

    @Test
    void theFirstPutCreatesTheRowAndALaterOneUpdatesIt_FR024_FR025() throws Exception {
        String body = replaceBranchItem(Persona.MANAGER_A1, branchA1, classic,
                body("priceOverride", new BigDecimal("1600.00"), "isAvailable", true))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.itemId").value(classic.toString()))
            .andExpect(jsonPath("$.name").value("Classic Smash"))
            .andExpect(jsonPath("$.categoryName").value("Burgers"))
            .andExpect(jsonPath("$.isAvailable").value(true))
            .andExpect(jsonPath("$.isActive").value(true))
            .andReturn().getResponse().getContentAsString();
        assertThat(body).contains("\"basePrice\":1450.00,\"priceOverride\":1600.00,\"effectivePrice\":1600.00");
        assertThat(branchRowCount()).isEqualTo(1);
        assertThat(row().get("restaurant_id")).isEqualTo(restaurantA);
        assertThat(row().get("tenant_id")).isEqualTo(tenantA);
        assertThat((BigDecimal) row().get("price_override")).isEqualByComparingTo("1600");

        replaceBranchItem(Persona.MANAGER_A1, branchA1, classic, body("priceOverride", 1700.5, "isAvailable", false))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isAvailable").value(false));
        assertThat(branchRowCount()).isEqualTo(1);
        assertThat((BigDecimal) row().get("price_override")).isEqualTo(new BigDecimal("1700.50"));
        assertThat(row().get("is_available")).isEqualTo(false);
    }

    @Test
    void nullOverrideClearsItAndKeepsTheRow() throws Exception {
        insertBranchMenuItem(tenantA, restaurantA, branchA1, classic, "1600.00", false);

        String body = replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", null, "isAvailable", false))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        assertThat(body).contains("\"priceOverride\":null,\"effectivePrice\":1450.00");
        assertThat(branchRowCount()).isEqualTo(1);
        assertThat(row().get("price_override")).isNull();
        assertThat(row().get("is_available")).isEqualTo(false);
        JsonNode price = details(audit(PRICE_CHANGED).get(0));
        assertThat(price.get("oldPriceOverride").asString()).isEqualTo("1600.00");
        assertThat(price.has("newPriceOverride")).isFalse();
        assertThat(audit(AVAILABILITY_CHANGED)).isEmpty();
    }

    @Test
    void anOverrideEqualToTheBasePriceIsStoredAsAnOverride() throws Exception {
        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1450, "isAvailable", true))
            .andExpect(status().isOk());

        assertThat((BigDecimal) row().get("price_override")).isEqualTo(new BigDecimal("1450.00"));
        assertThat(audit(PRICE_CHANGED)).hasSize(1);
    }

    @Test
    void anInactiveItemMayStillBeConfigured_ADR12() throws Exception {
        jdbc.update("update menu_items set is_active = false where id = ?", classic);

        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1, "isAvailable", true))
            .andExpect(status().isOk()).andExpect(jsonPath("$.isActive").value(false));
        setAvailability(Persona.OWNER_A, branchA1, classic, false).andExpect(status().isOk());
    }

    @Test
    void invalidPricesAre400AndNeverRounded_ADR06() throws Exception {
        for (Object price : new Object[] {new BigDecimal("10.999"), -1, new BigDecimal("-0.01"), "abc",
                new BigDecimal("12345678901.00")}) {
            replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", price, "isAvailable", true))
                .andExpect(problem(400, VALIDATION_FAILED))
                .andExpect(jsonPath("$.errors.priceOverride").exists());
        }
        assertThat(branchRowCount()).isZero();
    }

    @Test
    void bothKeysAreRequiredForTheFullReplacement() throws Exception {
        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("isAvailable", true))
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.priceOverride").value("is required; send null to use the base price"));
        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1600))
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.isAvailable").exists());
        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1600, "isAvailable", null))
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.isAvailable").exists());
        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1600, "isAvailable", "yes"))
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.isAvailable").exists());
        perform(Persona.OWNER_A, put(BRANCH_MENU_ITEM, tenantA, branchA1, classic)
                .contentType(MediaType.APPLICATION_JSON).content("{"))
            .andExpect(problem(400, "MALFORMED_REQUEST"));
        assertThat(branchRowCount()).isZero();
    }

    @Test
    void theAvailabilityEndpointNeedsIsAvailableAndRejectsOtherFields() throws Exception {
        performJson(Persona.OWNER_A, put(BRANCH_MENU_AVAILABILITY, tenantA, branchA1, classic), body())
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.isAvailable").exists());
        setAvailability(Persona.OWNER_A, branchA1, classic, null)
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.isAvailable").exists());
        performJson(Persona.OWNER_A, put(BRANCH_MENU_AVAILABILITY, tenantA, branchA1, classic),
                body("isAvailable", false, "priceOverride", 1))
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.priceOverride").value("is not a known field"));
        assertThat(branchRowCount()).isZero();
    }

    @Test
    void theAvailabilityEndpointNeverTouchesThePrice() throws Exception {
        insertBranchMenuItem(tenantA, restaurantA, branchA1, classic, "1600.00", true);

        setAvailability(Persona.CASHIER_A1, branchA1, classic, false)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isAvailable").value(false))
            .andExpect(jsonPath("$.priceOverride").value(1600.00));

        assertThat((BigDecimal) row().get("price_override")).isEqualByComparingTo("1600");
        assertThat(audit(PRICE_CHANGED)).isEmpty();
        assertThat(audit(AVAILABILITY_CHANGED)).hasSize(1);
    }

    @Test
    void repeatingARequestChangesNothing_idempotent() throws Exception {
        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1600, "isAvailable", false))
            .andExpect(status().isOk());
        backdateRow();
        Timestamp before = updatedAt();
        events.clear();

        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1600.0, "isAvailable", false))
            .andExpect(status().isOk());
        setAvailability(Persona.OWNER_A, branchA1, classic, false).andExpect(status().isOk());

        assertThat(updatedAt()).isEqualTo(before);
        assertThat(branchRowCount()).isEqualTo(1);
        assertThat(audit(PRICE_CHANGED)).hasSize(1);
        assertThat(audit(AVAILABILITY_CHANGED)).hasSize(1);
        assertThat(events.itemAvailabilityChanged()).isEmpty();
    }

    @Test
    void aRealChangeMovesUpdatedAt() throws Exception {
        insertBranchMenuItem(tenantA, restaurantA, branchA1, classic, null, true);
        backdateRow();
        Timestamp before = updatedAt();

        setAvailability(Persona.OWNER_A, branchA1, classic, false).andExpect(status().isOk());

        assertThat(updatedAt()).isAfter(before);
    }

    @Test
    void aNoOpOnAMissingRowStillCreatesItWithTheDefaults() throws Exception {
        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", null, "isAvailable", true))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isAvailable").value(true))
            .andExpect(jsonPath("$.priceOverride").isEmpty());
        assertThat(row().get("price_override")).isNull();
        assertThat(row().get("is_available")).isEqualTo(true);
        assertThat(row().get("restaurant_id")).isEqualTo(restaurantA);

        setAvailability(Persona.OWNER_A, branchA2, classic, true).andExpect(status().isOk());
        assertThat(branchRowCount()).isEqualTo(2);
        assertThat(menuAuditCount()).isZero();
        assertThat(events.itemAvailabilityChanged()).isEmpty();
    }

    // ------------------------------------------------------- audit (FR-068)

    @Test
    void priceChangedFromAMissingRowHasNoOldOverrideAndTheBranchScope() throws Exception {
        replaceBranchItem(Persona.MANAGER_A1, branchA1, classic, body("priceOverride", 1600, "isAvailable", true))
            .andExpect(status().isOk());

        List<Map<String, Object>> rows = audit(PRICE_CHANGED);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).get("actor_user_id")).isEqualTo(userId(Persona.MANAGER_A1));
        assertThat(rows.get(0).get("entity_type")).isEqualTo("BRANCH_MENU_ITEM");
        assertThat(rows.get(0).get("entity_id")).isEqualTo(row().get("id"));
        JsonNode details = details(rows.get(0));
        assertThat(details.get("tenantId").asString()).isEqualTo(tenantA.toString());
        assertThat(details.get("restaurantId").asString()).isEqualTo(restaurantA.toString());
        assertThat(details.get("branchId").asString()).isEqualTo(branchA1.toString());
        assertThat(details.get("itemId").asString()).isEqualTo(classic.toString());
        assertThat(details.get("scope").asString()).isEqualTo("BRANCH_OVERRIDE");
        assertThat(details.has("oldPriceOverride")).isFalse();
        assertThat(details.get("newPriceOverride").asString()).isEqualTo("1600.00");
        assertThat(audit(AVAILABILITY_CHANGED)).isEmpty();
    }

    @Test
    void priceChangedRecordsOldAndNewOverride() throws Exception {
        insertBranchMenuItem(tenantA, restaurantA, branchA1, classic, "1600.00", true);

        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1650.25, "isAvailable", true))
            .andExpect(status().isOk());

        JsonNode details = details(audit(PRICE_CHANGED).get(0));
        assertThat(details.get("oldPriceOverride").asString()).isEqualTo("1600.00");
        assertThat(details.get("newPriceOverride").asString()).isEqualTo("1650.25");
    }

    @Test
    void anEqualAmountWithAnotherScaleIsNoChange() throws Exception {
        insertBranchMenuItem(tenantA, restaurantA, branchA1, classic, "10.00", true);

        replaceBranchItem(Persona.OWNER_A, branchA1, classic,
                body("priceOverride", new BigDecimal("10.0"), "isAvailable", true))
            .andExpect(status().isOk());

        assertThat(menuAuditCount()).isZero();
    }

    @Test
    void availabilityChangedFromAMissingRowStartsFromAvailable() throws Exception {
        setAvailability(Persona.CASHIER_A1, branchA1, classic, false).andExpect(status().isOk());

        List<Map<String, Object>> rows = audit(AVAILABILITY_CHANGED);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).get("actor_user_id")).isEqualTo(userId(Persona.CASHIER_A1));
        assertThat(rows.get(0).get("entity_type")).isEqualTo("BRANCH_MENU_ITEM");
        JsonNode details = details(rows.get(0));
        assertThat(details.get("branchId").asString()).isEqualTo(branchA1.toString());
        assertThat(details.get("itemId").asString()).isEqualTo(classic.toString());
        assertThat(details.get("oldIsAvailable").asBoolean()).isTrue();
        assertThat(details.get("newIsAvailable").asBoolean()).isFalse();

        setAvailability(Persona.CASHIER_A1, branchA1, classic, true).andExpect(status().isOk());
        JsonNode back = details(audit(AVAILABILITY_CHANGED).get(1));
        assertThat(back.get("oldIsAvailable").asBoolean()).isFalse();
        assertThat(back.get("newIsAvailable").asBoolean()).isTrue();
        assertThat(audit(PRICE_CHANGED)).isEmpty();
    }

    @Test
    void aCombinedChangeWritesBothEntries() throws Exception {
        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1600, "isAvailable", false))
            .andExpect(status().isOk());

        assertThat(audit(PRICE_CHANGED)).hasSize(1);
        assertThat(audit(AVAILABILITY_CHANGED)).hasSize(1);
        assertThat(menuAuditCount()).isEqualTo(2);
    }

    // ------------------------------------------------------------ events (ADR-04)

    @Test
    void aCommittedAvailabilityChangeDeliversExactlyOneEvent() throws Exception {
        setMembershipRole(Persona.CASHIER_A1, "KITCHEN_STAFF");
        setAvailability(Persona.CASHIER_A1, branchA1, classic, false).andExpect(status().isOk());
        setMembershipRole(Persona.CASHIER_A1, "CASHIER");

        assertThat(events.itemAvailabilityChanged())
            .containsExactly(new ItemAvailabilityChanged(tenantA, branchA1, classic, false));

        events.clear();
        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1600, "isAvailable", true))
            .andExpect(status().isOk());
        assertThat(events.itemAvailabilityChanged())
            .containsExactly(new ItemAvailabilityChanged(tenantA, branchA1, classic, true));
    }

    @Test
    void aPriceOnlyChangeOrANoOpDeliversNoEvent() throws Exception {
        replaceBranchItem(Persona.OWNER_A, branchA1, classic, body("priceOverride", 1600, "isAvailable", true))
            .andExpect(status().isOk());
        setAvailability(Persona.OWNER_A, branchA1, classic, true).andExpect(status().isOk());

        assertThat(events.itemAvailabilityChanged()).isEmpty();
    }

    @Test
    void aRefusedRequestDeliversNoEvent() throws Exception {
        UUID otherRestaurantsItem = insertItem(tenantA, restaurantA2, insertCategory(tenantA, restaurantA2, "P", 1),
            "Margherita", "2100.00", 1);

        setAvailability(Persona.OWNER_A, branchA1, otherRestaurantsItem, false).andExpect(problem(404, ITEM_NOT_FOUND));
        setAvailability(Persona.CASHIER_A1, branchA2, classic, false).andExpect(problem(403, BRANCH_FORBIDDEN));

        assertThat(events.itemAvailabilityChanged()).isEmpty();
    }
}
