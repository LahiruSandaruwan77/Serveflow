package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Who may use the branch menu endpoints (FR-004–FR-008, BR-001, BR-004, BR-006, BR-031, SRS 2.5, issue
 * #35): no token, another tenant, another tenant's branch, a suspended tenant and an inactive membership
 * for every endpoint; then roles and branches, and items of another restaurant.
 */
class BranchMenuIsolationTest extends MenuTestSupport {

    private UUID itemA;
    private UUID itemA2;
    private UUID itemB;

    @BeforeEach
    void seedMenu() {
        UUID burgers = insertCategory(tenantA, restaurantA, "Burgers", 1);
        itemA = insertItem(tenantA, restaurantA, burgers, "Classic Smash", "1450.00", 1);
        UUID pizzas = insertCategory(tenantA, restaurantA2, "Pizzas", 1);
        itemA2 = insertItem(tenantA, restaurantA2, pizzas, "Margherita", "2100.00", 1);
        UUID rice = insertCategory(tenantB, restaurantB, "Rice", 1);
        itemB = insertItem(tenantB, restaurantB, rice, "Kottu", "900.00", 1);
    }

    /** Every endpoint, as (tenant, branch) → request with a valid body for {@link #itemA}. */
    private Map<String, BiFunction<UUID, UUID, MockHttpServletRequestBuilder>> endpoints() {
        Map<String, BiFunction<UUID, UUID, MockHttpServletRequestBuilder>> endpoints = new LinkedHashMap<>();
        endpoints.put("list", (t, b) -> get(BRANCH_MENU, t, b));
        endpoints.put("replace", (t, b) -> json(put(BRANCH_MENU_ITEM, t, b, itemA),
            body("priceOverride", 1600, "isAvailable", true)));
        endpoints.put("availability", (t, b) -> json(put(BRANCH_MENU_AVAILABILITY, t, b, itemA),
            body("isAvailable", false)));
        return endpoints;
    }

    @Test
    void noTokenGets401() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertNoTokenGets401(tenant -> endpoint.apply(tenant, branchA1));
        }
    }

    @Test
    void otherTenantGets404_BR001() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertOtherTenantGets404(tenant -> endpoint.apply(tenant, branchA1));
        }
        assertThat(branchRowCount()).isZero();
    }

    @Test
    void anotherTenantsBranchOrAMalformedBranchIdGets404_FR007() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertOtherTenantsBranchGets404(endpoint);
            perform(Persona.OWNER_A, endpoint.apply(tenantA, UUID.randomUUID())).andExpect(problem(404, BRANCH_NOT_FOUND));
        }
        perform(Persona.OWNER_A, get(BRANCH_MENU, tenantA, "not-a-uuid")).andExpect(problem(404, BRANCH_NOT_FOUND));
        assertThat(branchRowCount()).isZero();
    }

    @Test
    void suspendedTenantGets403_BR031() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertSuspendedTenantGets403(tenant -> endpoint.apply(tenant, suspendedBranch));
        }
    }

    @Test
    void inactiveMembershipGets403_FR008() throws Exception {
        for (var endpoint : endpoints().values()) {
            assertInactiveMembershipGets403(tenant -> endpoint.apply(tenant, branchA1));
        }
    }

    // ------------------------------------------------------- roles and branches

    @Test
    void managerMayUseOwnBranchButNotAnotherBranchOfTheTenant_BR004() throws Exception {
        for (var endpoint : endpoints().values()) {
            perform(Persona.MANAGER_A1, endpoint.apply(tenantA, branchA1)).andExpect(status().isOk());
            assertUnassignedBranchGets403(endpoint);
        }
    }

    @Test
    void cashierAndKitchenStaffMayNotSetPrices_SRS25() throws Exception {
        assertCashierAndKitchenStaffGet403(tenant -> endpoints().get("replace").apply(tenant, branchA1));
        // The role is checked before the branch and the item.
        perform(Persona.CASHIER_A1, json(put(BRANCH_MENU_ITEM, tenantA, branchB1, "not-a-uuid"),
            body("priceOverride", null, "isAvailable", true))).andExpect(problem(403, FORBIDDEN));
        assertThat(branchRowCount()).isZero();
    }

    @Test
    void cashierAndKitchenStaffMayToggleAvailabilityOnlyAtTheirBranches_SRS25() throws Exception {
        for (String role : new String[] {"CASHIER", "KITCHEN_STAFF"}) {
            setMembershipRole(Persona.CASHIER_A1, role);
            setAvailability(Persona.CASHIER_A1, branchA1, itemA, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.isAvailable").value(false));
            setAvailability(Persona.CASHIER_A1, branchA1, itemA, true).andExpect(status().isOk());
            setAvailability(Persona.CASHIER_A1, branchA2, itemA, false).andExpect(problem(403, BRANCH_FORBIDDEN));
        }
        setMembershipRole(Persona.CASHIER_A1, "CASHIER");
        assertThat(count("select count(*) from branch_menu_items where branch_id = ?", branchA2)).isZero();
    }

    @Test
    void cashierAndKitchenStaffMayReadTheMenuOfTheirBranchesOnly() throws Exception {
        for (String role : new String[] {"CASHIER", "KITCHEN_STAFF"}) {
            setMembershipRole(Persona.CASHIER_A1, role);
            perform(Persona.CASHIER_A1, get(BRANCH_MENU, tenantA, branchA1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
            perform(Persona.CASHIER_A1, get(BRANCH_MENU, tenantA, branchA2)).andExpect(problem(403, BRANCH_FORBIDDEN));
        }
        setMembershipRole(Persona.CASHIER_A1, "CASHIER");
    }

    @Test
    void ownerAndAllBranchesManagerMayUseEveryBranch() throws Exception {
        Member allBranches = createMember("manager.all@example.lk", tenantA, "MANAGER", true, "ACTIVE");
        String allBranchesToken = login(allBranches.email()).accessToken();
        for (UUID branch : new UUID[] {branchA1, branchA2}) {
            for (var endpoint : endpoints().values()) {
                perform(Persona.OWNER_A, endpoint.apply(tenantA, branch)).andExpect(status().isOk());
                mvc.perform(endpoint.apply(tenantA, branch).header(HttpHeaders.AUTHORIZATION, "Bearer " + allBranchesToken))
                    .andExpect(status().isOk());
            }
        }
        // Branch A3 belongs to the second restaurant: its own item works there.
        setAvailability(Persona.OWNER_A, branchA3, itemA2, false).andExpect(status().isOk());
        perform(Persona.MANAGER_A3, get(BRANCH_MENU, tenantA, branchA3)).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].name").value("Margherita"));
    }

    // ------------------------------------------------------ restaurant integrity

    @Test
    void anItemOfAnotherRestaurantOrTenantOrAnUnknownItemIs404_BR006() throws Exception {
        for (Object item : new Object[] {itemA2, itemB, UUID.randomUUID(), "not-a-uuid"}) {
            performJson(Persona.OWNER_A, put(BRANCH_MENU_ITEM, tenantA, branchA1, item),
                body("priceOverride", 1, "isAvailable", false)).andExpect(problem(404, ITEM_NOT_FOUND));
            performJson(Persona.OWNER_A, put(BRANCH_MENU_AVAILABILITY, tenantA, branchA1, item),
                body("isAvailable", false)).andExpect(problem(404, ITEM_NOT_FOUND));
        }
        // Restaurant A's item under branch A3 of the second restaurant.
        setAvailability(Persona.OWNER_A, branchA3, itemA, false).andExpect(problem(404, ITEM_NOT_FOUND));
        assertThat(branchRowCount()).isZero();
        assertThat(menuAuditCount()).isZero();
    }

    @Test
    void theRestaurantIsAlwaysTheBranchesAndNeverFromTheBody_BR006() throws Exception {
        replaceBranchItem(Persona.OWNER_A, branchA1, itemA,
            body("priceOverride", 1600, "isAvailable", true, "restaurantId", restaurantA2))
            .andExpect(problem(400, VALIDATION_FAILED))
            .andExpect(jsonPath("$.errors.restaurantId").value("is not a known field"));
        setAvailability(Persona.OWNER_A, branchA1, itemA, false).andExpect(status().isOk());
        replaceBranchItem(Persona.OWNER_A, branchA2, itemA, body("priceOverride", 1600, "isAvailable", true))
            .andExpect(status().isOk());

        assertThat(count("select count(*) from branch_menu_items")).isEqualTo(2);
        assertThat(count("select count(*) from branch_menu_items where restaurant_id = ? and tenant_id = ?",
            restaurantA, tenantA)).isEqualTo(2);
    }

    @Test
    void anInactiveBranchCanStillBeReadAndEdited_ADR12() throws Exception {
        jdbc.update("update branches set status = 'INACTIVE' where id = ?", branchA1);
        for (var endpoint : endpoints().values()) {
            perform(Persona.OWNER_A, endpoint.apply(tenantA, branchA1)).andExpect(status().isOk());
        }
    }
}
