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
 * Who may use the modifier group endpoints (FR-004–FR-008, BR-001, BR-004, BR-031, SRS 2.5, decision D3,
 * issue #34), checked for every endpoint: no token, another tenant, another tenant's restaurant, CASHIER
 * and KITCHEN_STAFF, a suspended tenant, an inactive membership, and a manager of another restaurant. The
 * item route {@code PUT …/items/{itemId}/modifier-groups} is checked in {@link MenuIsolationTest}.
 */
class ModifierIsolationTest extends MenuTestSupport {

    private UUID groupA;
    private UUID optionA;

    @BeforeEach
    void seedMenu() {
        groupA = insertGroup(tenantA, restaurantA, "Size", 1, 1);
        optionA = insertOption(tenantA, groupA, "Regular", "0.00", 1);
        insertOption(tenantA, groupA, "Large", "250.00", 2);
    }

    /** Every endpoint, as (tenant, restaurant) → request with a valid body. */
    private Map<String, BiFunction<UUID, UUID, MockHttpServletRequestBuilder>> endpoints() {
        Map<String, BiFunction<UUID, UUID, MockHttpServletRequestBuilder>> endpoints = new LinkedHashMap<>();
        endpoints.put("list groups", (t, r) -> get(GROUPS, t, r));
        endpoints.put("create group", (t, r) -> json(post(GROUPS, t, r), groupBody("Extras", 0, 2, List.of())));
        endpoints.put("get group", (t, r) -> get(GROUP, t, r, groupA));
        endpoints.put("update group", (t, r) -> json(patch(GROUP, t, r, groupA), body("name", "Sizes")));
        endpoints.put("add option", (t, r) -> json(post(OPTIONS, t, r, groupA), option("Medium", 100)));
        endpoints.put("update option", (t, r) -> json(patch(OPTION, t, r, groupA, optionA), body("name", "Small")));
        // The group's current options (other endpoints in the loop may have added some).
        endpoints.put("reorder options", (t, r) -> json(put(OPTION_ORDER, t, r, groupA), body("orderedIds",
            jdbc.queryForList("select id from modifier_options where modifier_group_id = ? order by id desc",
                UUID.class, groupA))));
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
        perform(Persona.OWNER_A, get(GROUPS, tenantA, "not-a-uuid")).andExpect(problem(404, RESTAURANT_NOT_FOUND));
    }

    @Test
    void cashierAndKitchenStaffGet403_SRS25() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertCashierAndKitchenStaffGet403(tenant -> endpoint.apply(tenant, restaurantA));
        }
        assertNothingChanged();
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
        assertNothingChanged();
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
        }
        // MANAGER_A3 works on their own restaurant.
        perform(Persona.MANAGER_A3, get(GROUPS, tenantA, restaurantA2)).andExpect(status().isOk());
    }

    @Test
    void anInactiveRestaurantsModifiersCanStillBeReadAndEdited_ADR12() throws Exception {
        setRestaurantStatus(restaurantA, "INACTIVE");
        for (var endpoint : endpoints().values()) {
            perform(Persona.OWNER_A, endpoint.apply(tenantA, restaurantA)).andExpect(status().is2xxSuccessful());
        }
    }

    private void assertNothingChanged() {
        assertThat(count("select count(*) from modifier_groups")).isEqualTo(1);
        assertThat(count("select count(*) from modifier_options")).isEqualTo(2);
        assertThat(jdbc.queryForObject("select name from modifier_groups where id = ?", String.class, groupA))
            .isEqualTo("Size");
        assertThat(jdbc.queryForObject("select name from modifier_options where id = ?", String.class, optionA))
            .isEqualTo("Regular");
    }
}
