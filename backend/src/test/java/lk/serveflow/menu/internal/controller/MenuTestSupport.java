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

/** Requests, data and checks shared by the menu tests (FR-020–FR-023, issue #33; FR-076–FR-078, issue #34). */
abstract class MenuTestSupport extends TenantIsolationTest {

    static final String CATEGORIES = "/api/v1/tenants/{tenantId}/restaurants/{restaurantId}/categories";
    static final String CATEGORY = CATEGORIES + "/{categoryId}";
    static final String CATEGORY_ORDER = CATEGORIES + "/order";
    static final String ITEMS = "/api/v1/tenants/{tenantId}/restaurants/{restaurantId}/items";
    static final String ITEM = ITEMS + "/{itemId}";
    static final String ITEM_GROUPS = ITEM + "/modifier-groups";
    static final String GROUPS = "/api/v1/tenants/{tenantId}/restaurants/{restaurantId}/modifier-groups";
    static final String GROUP = GROUPS + "/{groupId}";
    static final String OPTIONS = GROUP + "/options";
    static final String OPTION = OPTIONS + "/{optionId}";
    static final String OPTION_ORDER = OPTIONS + "/order";
    static final String BRANCH_MENU = "/api/v1/tenants/{tenantId}/branches/{branchId}/menu-items";
    static final String BRANCH_MENU_ITEM = BRANCH_MENU + "/{itemId}";
    static final String BRANCH_MENU_AVAILABILITY = BRANCH_MENU_ITEM + "/availability";

    static final String AVAILABILITY_CHANGED = "AVAILABILITY_CHANGED";

    static final String PRICE_CHANGED = "PRICE_CHANGED";
    static final String MENU_CATEGORY_NOT_FOUND = "MENU_CATEGORY_NOT_FOUND";
    static final String ITEM_NOT_FOUND = "ITEM_NOT_FOUND";
    static final String CATEGORY_NOT_FOUND = "CATEGORY_NOT_FOUND";
    static final String INVALID_ORDER = "INVALID_ORDER";
    static final String INVALID_IMAGE_URL = "INVALID_IMAGE_URL";
    static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    static final String GROUP_NOT_FOUND = "GROUP_NOT_FOUND";
    static final String OPTION_NOT_FOUND = "OPTION_NOT_FOUND";
    static final String MODIFIER_GROUP_NOT_FOUND = "MODIFIER_GROUP_NOT_FOUND";
    static final String GROUP_MIN_EXCEEDS_OPTIONS = "GROUP_MIN_EXCEEDS_OPTIONS";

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

    // -------------------------------------------------------- modifier groups

    /** An option of a create-group body. */
    static Map<String, Object> option(String name, Object additionalPrice) {
        return body("name", name, "additionalPrice", additionalPrice);
    }

    static Map<String, Object> groupBody(String name, int min, int max, List<?> options) {
        return body("name", name, "minSelections", min, "maxSelections", max, "options", options);
    }

    ResultActions createGroup(Persona persona, UUID restaurantId, Map<String, Object> body) throws Exception {
        return performJson(persona, post(GROUPS, tenantA, restaurantId), body);
    }

    /** Creates a group in tenant A as OWNER_A and returns it. */
    JsonNode group(UUID restaurantId, String name, int min, int max, List<?> options) throws Exception {
        return json(createGroup(Persona.OWNER_A, restaurantId, groupBody(name, min, max, options))
            .andExpect(status().isCreated()));
    }

    ResultActions updateGroup(Persona persona, UUID groupId, Map<String, Object> body) throws Exception {
        return performJson(persona, patch(GROUP, tenantA, restaurantA, groupId), body);
    }

    ResultActions addOption(Persona persona, UUID groupId, Map<String, Object> body) throws Exception {
        return performJson(persona, post(OPTIONS, tenantA, restaurantA, groupId), body);
    }

    ResultActions updateOption(Persona persona, UUID groupId, UUID optionId, Map<String, Object> body)
            throws Exception {
        return performJson(persona, patch(OPTION, tenantA, restaurantA, groupId, optionId), body);
    }

    ResultActions reorderOptions(Persona persona, UUID groupId, List<?> orderedIds) throws Exception {
        return performJson(persona, put(OPTION_ORDER, tenantA, restaurantA, groupId), body("orderedIds", orderedIds));
    }

    ResultActions assignGroups(Persona persona, UUID itemId, List<?> groupIds) throws Exception {
        return performJson(persona, put(ITEM_GROUPS, tenantA, restaurantA, itemId), body("groupIds", groupIds));
    }

    /** The option ids of a group response, in response order. */
    static List<UUID> optionIds(JsonNode group) {
        return group.get("options").values().stream().map(MenuTestSupport::id).toList();
    }

    /** Inserts a group directly, e.g. for another tenant's restaurant. */
    UUID insertGroup(UUID tenantId, UUID restaurantId, String name, int min, int max) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into modifier_groups (id, tenant_id, restaurant_id, name, min_selections, max_selections)
            values (?, ?, ?, ?, ?, ?)
            """, id, tenantId, restaurantId, name, min, max);
        return id;
    }

    UUID insertOption(UUID tenantId, UUID groupId, String name, String price, int displayOrder) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into modifier_options (id, tenant_id, modifier_group_id, name, additional_price, display_order)
            values (?, ?, ?, ?, ?, ?)
            """, id, tenantId, groupId, name, new BigDecimal(price), displayOrder);
        return id;
    }

    void attach(UUID tenantId, UUID restaurantId, UUID itemId, UUID groupId, int displayOrder) {
        jdbc.update("""
            insert into item_modifier_groups (id, tenant_id, restaurant_id, menu_item_id, modifier_group_id, display_order)
            values (?, ?, ?, ?, ?, ?)
            """, UUID.randomUUID(), tenantId, restaurantId, itemId, groupId, displayOrder);
    }

    // ------------------------------------------------------------ branch menu

    /** {@code PUT …/branches/{branchId}/menu-items/{itemId}} in tenant A. */
    ResultActions replaceBranchItem(Persona persona, UUID branchId, UUID itemId, Map<String, Object> body)
            throws Exception {
        return performJson(persona, put(BRANCH_MENU_ITEM, tenantA, branchId, itemId), body);
    }

    /** {@code PUT …/menu-items/{itemId}/availability} in tenant A with {@code {"isAvailable": value}}. */
    ResultActions setAvailability(Persona persona, UUID branchId, UUID itemId, Object isAvailable) throws Exception {
        return performJson(persona, put(BRANCH_MENU_AVAILABILITY, tenantA, branchId, itemId),
            body("isAvailable", isAvailable));
    }

    /** Inserts a branch row directly; {@code priceOverride} may be {@code null}. */
    void insertBranchMenuItem(UUID tenantId, UUID restaurantId, UUID branchId, UUID itemId, String priceOverride,
                              boolean available) {
        jdbc.update("""
            insert into branch_menu_items (id, tenant_id, restaurant_id, branch_id, menu_item_id, price_override, is_available)
            values (?, ?, ?, ?, ?, ?, ?)
            """, UUID.randomUUID(), tenantId, restaurantId, branchId, itemId,
            priceOverride == null ? null : new BigDecimal(priceOverride), available);
    }

    int branchRowCount() {
        return count("select count(*) from branch_menu_items");
    }
}
