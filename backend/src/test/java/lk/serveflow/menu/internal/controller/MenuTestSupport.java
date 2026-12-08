package lk.serveflow.menu.internal.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.shared.testsupport.TenantIsolationTest;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/** Requests, data and checks shared by the menu tests (FR-020–FR-023, issue #33). */
abstract class MenuTestSupport extends TenantIsolationTest {

    static final String CATEGORIES = "/api/v1/tenants/{tenantId}/restaurants/{restaurantId}/categories";
    static final String CATEGORY = CATEGORIES + "/{categoryId}";
    static final String CATEGORY_ORDER = CATEGORIES + "/order";
    static final String ITEMS = "/api/v1/tenants/{tenantId}/restaurants/{restaurantId}/items";
    static final String ITEM = ITEMS + "/{itemId}";

    static final String PRICE_CHANGED = "PRICE_CHANGED";
    static final String MENU_CATEGORY_NOT_FOUND = "MENU_CATEGORY_NOT_FOUND";
    static final String ITEM_NOT_FOUND = "ITEM_NOT_FOUND";
    static final String CATEGORY_NOT_FOUND = "CATEGORY_NOT_FOUND";
    static final String INVALID_ORDER = "INVALID_ORDER";
    static final String INVALID_IMAGE_URL = "INVALID_IMAGE_URL";
    static final String VALIDATION_FAILED = "VALIDATION_FAILED";

    /** Restaurant-level tests need tenant A's second restaurant and its manager (decision D3). */
    @Override
    protected boolean seedsSecondRestaurant() {
        return true;
    }

    static Map<String, Object> body(Object... keysAndValues) {
        Map<String, Object> body = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            body.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return body;
    }

    static JsonNode json(ResultActions result) throws Exception {
        return JSON.readTree(result.andReturn().getResponse().getContentAsString());
    }

    // ------------------------------------------------------------- categories

    ResultActions createCategory(Persona persona, UUID restaurantId, Map<String, Object> body) throws Exception {
        return performJson(persona, post(CATEGORIES, tenantA, restaurantId), body);
    }

    /** Creates a category in tenant A as OWNER_A and returns its id. */
    UUID category(UUID restaurantId, String name) throws Exception {
        JsonNode created = json(createCategory(Persona.OWNER_A, restaurantId, body("name", name))
            .andExpect(status().isCreated()));
        return UUID.fromString(created.get("id").asString());
    }

    ResultActions updateCategory(Persona persona, UUID categoryId, Map<String, Object> body) throws Exception {
        return performJson(persona, patch(CATEGORY, tenantA, restaurantA, categoryId), body);
    }

    ResultActions reorder(Persona persona, UUID restaurantId, List<?> orderedIds) throws Exception {
        return performJson(persona, put(CATEGORY_ORDER, tenantA, restaurantId), body("orderedIds", orderedIds));
    }

    /** Tenant A's categories of {@code restaurantId} as OWNER_A, in list order. */
    JsonNode categories(UUID restaurantId) throws Exception {
        return json(perform(Persona.OWNER_A, get(CATEGORIES, tenantA, restaurantId)).andExpect(status().isOk()));
    }

    static List<String> names(JsonNode array) {
        return array.values().stream().map(node -> node.get("name").asString()).toList();
    }

    // ------------------------------------------------------------------ items

    ResultActions createItem(Persona persona, UUID restaurantId, Map<String, Object> body) throws Exception {
        return performJson(persona, post(ITEMS, tenantA, restaurantId), body);
    }

    /** Creates an item in restaurant A as OWNER_A and returns it. */
    JsonNode item(UUID categoryId, String name, String price) throws Exception {
        return json(createItem(Persona.OWNER_A, restaurantA,
            body("categoryId", categoryId, "name", name, "basePrice", new BigDecimal(price)))
            .andExpect(status().isCreated()));
    }

    static UUID id(JsonNode node) {
        return UUID.fromString(node.get("id").asString());
    }

    ResultActions updateItem(Persona persona, UUID itemId, Map<String, Object> body) throws Exception {
        return performJson(persona, patch(ITEM, tenantA, restaurantA, itemId), body);
    }

    // ------------------------------------------------------------------- data

    int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    /** Audit rows other than the persona logins ({@code LOGIN_SUCCEEDED}) that every test makes. */
    int menuAuditCount() {
        return count("select count(*) from audit_logs where action not like 'LOGIN%'");
    }

    int auditCount(String action) {
        return count("select count(*) from audit_logs where action = ?", action);
    }

    JsonNode auditDetails(String action) {
        return JSON.readTree(jdbc.queryForObject("select details::text from audit_logs where action = ?",
            String.class, action));
    }

    void setRestaurantStatus(UUID restaurantId, String status) {
        jdbc.update("update restaurants set status = ? where id = ?", status, restaurantId);
    }

    /** Inserts a category directly, e.g. for another tenant's restaurant. */
    UUID insertCategory(UUID tenantId, UUID restaurantId, String name, int displayOrder) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into menu_categories (id, tenant_id, restaurant_id, name, display_order) values (?, ?, ?, ?, ?)
            """, id, tenantId, restaurantId, name, displayOrder);
        return id;
    }

    UUID insertItem(UUID tenantId, UUID restaurantId, UUID categoryId, String name, String price, int displayOrder) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into menu_items (id, tenant_id, restaurant_id, category_id, name, base_price, display_order)
            values (?, ?, ?, ?, ?, ?, ?)
            """, id, tenantId, restaurantId, categoryId, name, new BigDecimal(price), displayOrder);
        return id;
    }
}
