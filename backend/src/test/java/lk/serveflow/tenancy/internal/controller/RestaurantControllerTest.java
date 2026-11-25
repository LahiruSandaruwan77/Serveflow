package lk.serveflow.tenancy.internal.controller;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import lk.serveflow.shared.testsupport.TenantIsolationTest;
import org.junit.jupiter.api.Test;

/** {@code GET /api/v1/tenants/{tenantId}/restaurants} (BR-001, BR-002, issue #16). */
class RestaurantControllerTest extends TenantIsolationTest {

    private static final String RESTAURANTS = "/api/v1/tenants/{tenantId}/restaurants";

    @Test
    void anyMemberListsTheTenantsRestaurantsOrderedByName() throws Exception {
        UUID cafe = insertRestaurant(tenantA, "Arabica Cafe");

        for (Persona persona : new Persona[] {Persona.OWNER_A, Persona.MANAGER_A1, Persona.CASHIER_A1}) {
            perform(persona, get(RESTAURANTS, tenantA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(cafe.toString(), restaurantA.toString())))
                .andExpect(jsonPath("$[0]", aMapWithSize(5)))
                .andExpect(jsonPath("$[1].name").value("Burger House"))
                .andExpect(jsonPath("$[1].status").value("ACTIVE"));
        }
    }

    @Test
    void neverListsAnotherTenantsRestaurants() throws Exception {
        perform(Persona.OWNER_B, get(RESTAURANTS, tenantB))
            .andExpect(jsonPath("$[*].id", contains(restaurantB.toString())));
        assertOtherTenantGets404(tenant -> get(RESTAURANTS, tenant));
    }
}
