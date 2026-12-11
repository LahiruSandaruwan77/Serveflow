package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Who may use the menu endpoints (FR-004–FR-008, BR-001, BR-004, BR-031, SRS 2.5, decision D3, issues
 * #33 and #34, including {@code PUT …/items/{itemId}/modifier-groups}), checked for every endpoint: no token, another tenant, another tenant's restaurant, CASHIER and
 * KITCHEN_STAFF, a suspended tenant, an inactive membership, and a manager of another restaurant.
 */
class MenuIsolationTest extends MenuTestSupport {

    private UUID categoryA;
    private UUID itemA;
    private UUID groupA;

    @BeforeEach
    void seedMenu() {
        categoryA = insertCategory(tenantA, restaurantA, "Burgers", 1);
        itemA = insertItem(tenantA, restaurantA, categoryA, "Classic Smash", "1450.00", 1);
        groupA = insertGroup(tenantA, restaurantA, "Size", 0, 1);
    }

    /** Every endpoint, as (tenant, restaurant) → request with a valid body. */
    private Map<String, BiFunction<UUID, UUID, MockHttpServletRequestBuilder>> endpoints() {
        Map<String, BiFunction<UUID, UUID, MockHttpServletRequestBuilder>> endpoints = new LinkedHashMap<>();
        endpoints.put("list categories", (t, r) -> get(CATEGORIES, t, r));
        endpoints.put("create category", (t, r) -> json(post(CATEGORIES, t, r), body("name", "Drinks")));
        endpoints.put("update category", (t, r) -> json(patch(CATEGORY, t, r, categoryA), body("name", "Smash")));
        // The restaurant's current categories (other endpoints in the loop may have added some).
        endpoints.put("reorder categories", (t, r) -> json(put(CATEGORY_ORDER, t, r), body("orderedIds",
            jdbc.queryForList("select id from menu_categories where restaurant_id = ? order by id desc", UUID.class,
                r))));
        endpoints.put("list items", (t, r) -> get(ITEMS, t, r));
        endpoints.put("get item", (t, r) -> get(ITEM, t, r, itemA));
        endpoints.put("create item", (t, r) -> json(post(ITEMS, t, r),
            body("categoryId", categoryA, "name", "Fries", "basePrice", 450)));
        endpoints.put("update item", (t, r) -> json(patch(ITEM, t, r, itemA), body("name", "Double Smash")));
        endpoints.put("assign modifier groups", (t, r) -> json(put(ITEM_GROUPS, t, r, itemA),
            body("groupIds", List.of(groupA))));
        return endpoints;
    }

    @Test
    void noTokenGets401() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertNoTokenGets401(tenant -> endpoint.apply(tenant, restaurantA));
        }
    }

    @Test
    void otherTenantGets404_BR001() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertOtherTenantGets404(tenant -> endpoint.apply(tenant, restaurantA));
        }
    }

    @Test
    void anotherTenantsRestaurantUnderTenantAsPathGets404_FR007() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertOtherTenantsRestaurantGets404(endpoint);
        }
        perform(Persona.OWNER_A, get(CATEGORIES, tenantA, "not-a-uuid")).andExpect(problem(404, RESTAURANT_NOT_FOUND));
    }

    @Test
    void cashierAndKitchenStaffGet403_SRS25() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertCashierAndKitchenStaffGet403(tenant -> endpoint.apply(tenant, restaurantA));
        }
        assertThat(count("select count(*) from item_modifier_groups")).isZero();
    }

    @Test
    void suspendedTenantGets403_BR031() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertSuspendedTenantGets403(tenant -> endpoint.apply(tenant, suspendedRestaurant));
        }
    }

    @Test
    void inactiveMembershipGets403_FR008() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertInactiveMembershipGets403(tenant -> endpoint.apply(tenant, restaurantA));
        }
    }

    @Test
    void managerOfAnotherRestaurantGets403RestaurantForbidden_D3() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertOtherRestaurantsManagerGets403(endpoint);
        }
        assertThat(count("select count(*) from menu_categories")).isEqualTo(1);
        assertThat(count("select count(*) from menu_items")).isEqualTo(1);
        assertThat(count("select count(*) from item_modifier_groups")).isZero();
    }
    @Test
    void ownerAndManagersOfTheRestaurantAreAllowed_D3() throws Exception {
        Member allBranches = createMember("manager.all@example.lk", tenantA, "MANAGER", true, "ACTIVE");
        String allBranchesToken = login(allBranches.email()).accessToken();
        for (var endpoint : endpoints().entrySet()) {
            perform(Persona.OWNER_A, endpoint.getValue().apply(tenantA, restaurantA))
                .andExpect(status().is2xxSuccessful());
            // MANAGER_A1 is restricted to A1, a branch of restaurant A.
            perform(Persona.MANAGER_A1, endpoint.getValue().apply(tenantA, restaurantA))
                .andExpect(status().is2xxSuccessful());
            mvc.perform(endpoint.getValue().apply(tenantA, restaurantA)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + allBranchesToken))
                .andExpect(status().is2xxSuccessful());
            // MANAGER_A3 works on their own restaurant.
            perform(Persona.MANAGER_A3, get(CATEGORIES, tenantA, restaurantA2)).andExpect(status().isOk());
        }
    }

    @Test
    void aManagersInactiveBranchStillCountsForTheRestaurant_D3() throws Exception {
        jdbc.update("update branches set status = 'INACTIVE' where id = ?", branchA3);
        perform(Persona.MANAGER_A3, get(CATEGORIES, tenantA, restaurantA2)).andExpect(status().isOk());
    }

    @Test
    void anInactiveRestaurantsMenuCanStillBeReadAndEdited_ADR12() throws Exception {
        setRestaurantStatus(restaurantA, "INACTIVE");
        for (var endpoint : endpoints().values()) {
            perform(Persona.OWNER_A, endpoint.apply(tenantA, restaurantA)).andExpect(status().is2xxSuccessful());
        }
    }
}
