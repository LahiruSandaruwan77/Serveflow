package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.shared.testsupport.TenantIsolationTest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Restaurants API (FR-011, BR-001, BR-002, ADR-12, FR-068, SRS 2.5, issues #16, #29). */
class RestaurantControllerTest extends TenantIsolationTest {

    private static final String RESTAURANTS = "/api/v1/tenants/{tenantId}/restaurants";
    private static final String RESTAURANT = "/api/v1/tenants/{tenantId}/restaurants/{restaurantId}";

    private static Map<String, Object> body(Object... keysAndValues) {
        Map<String, Object> body = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            body.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return body;
    }

    private int auditCount(String action) {
        return jdbc.queryForObject("select count(*) from audit_logs where action = ?", Integer.class, action);
    }

    private JsonNode auditDetails(String action) {
        return JSON.readTree(jdbc.queryForObject("select details::text from audit_logs where action = ?", String.class,
            action));
    }

    private Map<String, Object> restaurantRow(UUID id) {
        return jdbc.queryForMap("select tenant_id, name, description, status from restaurants where id = ?", id);
    }

    private UUID create(Persona persona, UUID tenant, Map<String, Object> body) throws Exception {
        String json = performJson(persona, post(RESTAURANTS, tenant), body)
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(JSON.readTree(json).get("id").asString());
    }

    // ------------------------------------------------------------------ list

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

    // ------------------------------------------------------------- isolation

    @Test
    void newEndpointsNeedAToken() throws Exception {
        assertNoTokenGets401(tenant -> get(RESTAURANT, tenant, restaurantA));
        assertNoTokenGets401(tenant -> json(post(RESTAURANTS, tenant), body("name", "X")));
        assertNoTokenGets401(tenant -> json(patch(RESTAURANT, tenant, restaurantA), body("name", "X")));
        assertThat(restaurantRow(restaurantA).get("name")).isEqualTo("Burger House");
    }

    @Test
    void anotherTenantGets404OnEveryNewEndpoint() throws Exception {
        assertOtherTenantGets404(tenant -> get(RESTAURANT, tenant, restaurantA));
        assertOtherTenantGets404(tenant -> json(post(RESTAURANTS, tenant), body("name", "Intruder")));
        assertOtherTenantGets404(tenant -> json(patch(RESTAURANT, tenant, restaurantA), body("name", "Hijacked")));

        assertThat(jdbc.queryForObject("select count(*) from restaurants where tenant_id = ?", Integer.class, tenantA))
            .isEqualTo(1);
        assertThat(restaurantRow(restaurantA).get("name")).isEqualTo("Burger House");
    }

    @Test
    void suspendedTenantAndInactiveMembershipGet403_BR031() throws Exception {
        UUID suspendedRestaurant = jdbc.queryForObject("select id from restaurants where tenant_id = ?", UUID.class,
            suspendedTenant);
        assertSuspendedTenantGets403(tenant -> get(RESTAURANT, tenant, suspendedRestaurant));
        assertSuspendedTenantGets403(tenant -> json(post(RESTAURANTS, tenant), body("name", "X")));
        assertSuspendedTenantGets403(tenant -> json(patch(RESTAURANT, tenant, suspendedRestaurant), body("name", "X")));

        assertInactiveMembershipGets403(tenant -> get(RESTAURANT, tenant, restaurantA));
        assertInactiveMembershipGets403(tenant -> json(post(RESTAURANTS, tenant), body("name", "X")));
        assertInactiveMembershipGets403(tenant -> json(patch(RESTAURANT, tenant, restaurantA), body("name", "X")));
        assertThat(auditCount("RESTAURANT_CREATED") + auditCount("RESTAURANT_UPDATED")).isZero();
    }

    // ---------------------------------------------------------------- detail

    @Test
    void anyMemberGetsARestaurant() throws Exception {
        for (Persona persona : new Persona[] {Persona.OWNER_A, Persona.MANAGER_A1, Persona.CASHIER_A1}) {
            perform(persona, get(RESTAURANT, tenantA, restaurantA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(5)))
                .andExpect(jsonPath("$.id").value(restaurantA.toString()))
                .andExpect(jsonPath("$.name").value("Burger House"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        }
    }

    @Test
    void unknownMalformedOrOtherTenantsRestaurantIs404WithTheSameBody() throws Exception {
        String other = perform(Persona.OWNER_A, get(RESTAURANT, tenantA, restaurantB))
            .andExpect(problem(404, "RESTAURANT_NOT_FOUND")).andReturn().getResponse().getContentAsString();
        String unknown = perform(Persona.OWNER_A, get(RESTAURANT, tenantA, UUID.randomUUID()))
            .andExpect(problem(404, "RESTAURANT_NOT_FOUND")).andReturn().getResponse().getContentAsString();
        perform(Persona.OWNER_A, get(RESTAURANT, tenantA, "not-a-uuid")).andExpect(problem(404, "RESTAURANT_NOT_FOUND"));

        assertThat(withoutInstance(other)).isEqualTo(withoutInstance(unknown));
    }

    // ---------------------------------------------------------------- create

    @Test
    void ownerCreatesARestaurantInTheTenantOfThePath_FR011() throws Exception {
        String json = performJson(Persona.OWNER_A, post(RESTAURANTS, tenantA),
                body("name", "  Pizza Corner ", "description", "Wood-fired"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$", aMapWithSize(5)))
            .andExpect(jsonPath("$.name").value("Pizza Corner"))
            .andExpect(jsonPath("$.description").value("Wood-fired"))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(JSON.readTree(json).get("id").asString());

        assertThat(restaurantRow(id)).containsEntry("tenant_id", tenantA).containsEntry("name", "Pizza Corner");
        perform(Persona.CASHIER_A1, get(RESTAURANT, tenantA, id)).andExpect(status().isOk());

        Map<String, Object> audit = jdbc.queryForMap(
            "select tenant_id, actor_user_id, entity_type, entity_id from audit_logs where action = 'RESTAURANT_CREATED'");
        assertThat(audit.get("tenant_id")).isEqualTo(tenantA);
        assertThat(audit.get("actor_user_id")).isEqualTo(userId(Persona.OWNER_A));
        assertThat(audit.get("entity_type")).isEqualTo("RESTAURANT");
        assertThat(audit.get("entity_id")).isEqualTo(id);
        JsonNode details = auditDetails("RESTAURANT_CREATED");
        assertThat(details.get("restaurantId").asString()).isEqualTo(id.toString());
        assertThat(details.get("tenantId").asString()).isEqualTo(tenantA.toString());
    }

    @Test
    void createdRestaurantIsNeverVisibleToAnotherTenant_BR001() throws Exception {
        UUID id = create(Persona.OWNER_A, tenantA, body("name", "Secret Kitchen"));

        perform(Persona.OWNER_B, get(RESTAURANTS, tenantB))
            .andExpect(jsonPath("$[*].id", contains(restaurantB.toString())));
        perform(Persona.OWNER_B, get(RESTAURANT, tenantB, id)).andExpect(problem(404, "RESTAURANT_NOT_FOUND"));
        performJson(Persona.OWNER_B, patch(RESTAURANT, tenantB, id), body("name", "Stolen"))
            .andExpect(problem(404, "RESTAURANT_NOT_FOUND"));
        assertThat(restaurantRow(id).get("name")).isEqualTo("Secret Kitchen");
    }

    @Test
    void blankDescriptionIsStoredAsNone() throws Exception {
        UUID id = create(Persona.OWNER_A, tenantA, body("name", "Plain", "description", "   "));
        assertThat(restaurantRow(id).get("description")).isNull();
    }

    @Test
    void onlyTheOwnerCreatesRestaurants_SRS25() throws Exception {
        performJson(Persona.MANAGER_A1, post(RESTAURANTS, tenantA), body("name", "X")).andExpect(problem(403, FORBIDDEN));
        performJson(Persona.CASHIER_A1, post(RESTAURANTS, tenantA), body("name", "X")).andExpect(problem(403, FORBIDDEN));
        setMembershipRole(Persona.CASHIER_A1, "KITCHEN_STAFF");
        performJson(Persona.CASHIER_A1, post(RESTAURANTS, tenantA), body("name", "X")).andExpect(problem(403, FORBIDDEN));

        assertThat(jdbc.queryForObject("select count(*) from restaurants where tenant_id = ?", Integer.class, tenantA))
            .isEqualTo(1);
        assertThat(auditCount("RESTAURANT_CREATED")).isZero();
    }

    @Test
    void createValidatesFieldsAndRejectsUnknownOnes() throws Exception {
        performJson(Persona.OWNER_A, post(RESTAURANTS, tenantA), body("name", " ", "description", "x".repeat(2001)))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.description").exists());
        performJson(Persona.OWNER_A, post(RESTAURANTS, tenantA), body("name", "X", "tenantId", tenantB.toString()))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.tenantId").value("is not a known field"));
        assertThat(auditCount("RESTAURANT_CREATED")).isZero();
    }

    // ----------------------------------------------------------------- patch

    @Test
    void ownerEditsARestaurant_FR011() throws Exception {
        jdbc.update("update restaurants set description = 'Old' where id = ?", restaurantA);

        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA), body("name", " Burger Barn "))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Burger Barn"))
            .andExpect(jsonPath("$.description").value("Old"));

        JsonNode details = auditDetails("RESTAURANT_UPDATED");
        assertThat(details.get("restaurantId").asString()).isEqualTo(restaurantA.toString());
        assertThat(details.get("changes").propertyNames()).containsExactly("name");
        assertThat(details.get("changes").get("name").get("old").asString()).isEqualTo("Burger House");
        assertThat(details.get("changes").get("name").get("new").asString()).isEqualTo("Burger Barn");
    }

    @Test
    void absentDescriptionStaysAndNullClearsIt() throws Exception {
        jdbc.update("update restaurants set description = 'Smash burgers' where id = ?", restaurantA);

        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA), body("name", "Burger House 2"))
            .andExpect(jsonPath("$.description").value("Smash burgers"));

        Map<String, Object> clear = new HashMap<>();
        clear.put("description", null);
        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA), clear)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.description").doesNotExist());
        assertThat(restaurantRow(restaurantA).get("description")).isNull();
        assertThat(auditCount("RESTAURANT_UPDATED")).isEqualTo(2);
    }

    @Test
    void explicitNullIsRejectedForNameAndStatus() throws Exception {
        Map<String, Object> nulls = new HashMap<>();
        nulls.put("name", null);
        nulls.put("status", null);

        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA), nulls)
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.status").exists());
        assertThat(restaurantRow(restaurantA)).containsEntry("name", "Burger House").containsEntry("status", "ACTIVE");
    }

    @Test
    void emptyBodyChangesNothingAndWritesNoAudit() throws Exception {
        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA), Map.of())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Burger House"));
        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA), body("name", "Burger House", "status", "ACTIVE"))
            .andExpect(status().isOk());
        assertThat(auditCount("RESTAURANT_UPDATED")).isZero();
    }

    @Test
    void otherTenantsRestaurantIdUnderOwnTenantIs404() throws Exception {
        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantB), body("name", "Hijacked"))
            .andExpect(problem(404, "RESTAURANT_NOT_FOUND"));
        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, "not-a-uuid"), body("name", "X"))
            .andExpect(problem(404, "RESTAURANT_NOT_FOUND"));
        assertThat(restaurantRow(restaurantB).get("name")).isEqualTo("Rice and Curry");
        assertThat(auditCount("RESTAURANT_UPDATED")).isZero();
    }

    @Test
    void onlyTheOwnerEditsRestaurants_SRS25() throws Exception {
        performJson(Persona.MANAGER_A1, patch(RESTAURANT, tenantA, restaurantA), body("name", "X"))
            .andExpect(problem(403, FORBIDDEN));
        performJson(Persona.CASHIER_A1, patch(RESTAURANT, tenantA, restaurantA), body("name", "X"))
            .andExpect(problem(403, FORBIDDEN));
        setMembershipRole(Persona.CASHIER_A1, "KITCHEN_STAFF");
        performJson(Persona.CASHIER_A1, patch(RESTAURANT, tenantA, restaurantA), body("name", "X"))
            .andExpect(problem(403, FORBIDDEN));
        assertThat(restaurantRow(restaurantA).get("name")).isEqualTo("Burger House");
    }

    @Test
    void deactivationIsBlockedWhileBranchesAreActive_ADR12() throws Exception {
        jdbc.update("update branches set status = 'INACTIVE' where id = ?", branchA1);   // A2 still ACTIVE

        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA), body("status", "INACTIVE", "name", "X"))
            .andExpect(problem(409, "RESTAURANT_HAS_ACTIVE_BRANCHES"));

        assertThat(restaurantRow(restaurantA)).containsEntry("status", "ACTIVE").containsEntry("name", "Burger House");
        assertThat(auditCount("RESTAURANT_UPDATED")).isZero();
    }

    @Test
    void deactivationIsAllowedOnceBranchesAreInactiveAndReactivationAlways() throws Exception {
        jdbc.update("update branches set status = 'INACTIVE' where restaurant_id = ?", restaurantA);

        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA), body("status", "INACTIVE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("INACTIVE"));
        assertThat(auditDetails("RESTAURANT_UPDATED").get("changes").get("status").get("new").asString())
            .isEqualTo("INACTIVE");

        jdbc.update("update branches set status = 'ACTIVE' where restaurant_id = ?", restaurantA);
        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA), body("status", "ACTIVE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertThat(jdbc.queryForObject("select count(*) from restaurants where id = ?", Integer.class, restaurantA))
            .isEqualTo(1);
        assertThat(auditCount("RESTAURANT_UPDATED")).isEqualTo(2);
    }

    @Test
    void restaurantWithoutBranchesCanBeDeactivated() throws Exception {
        UUID empty = create(Persona.OWNER_A, tenantA, body("name", "Empty"));

        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, empty), body("status", "INACTIVE"))
            .andExpect(status().isOk());
    }

    @Test
    void patchValidatesFieldsAndRejectsUnknownOnes() throws Exception {
        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA),
                body("name", "", "description", "x".repeat(2001), "status", "DELETED"))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.status").exists());
        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA),
                body("name", "", "description", "x".repeat(2001)))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.description").exists());
        performJson(Persona.OWNER_A, patch(RESTAURANT, tenantA, restaurantA), body("logoUrl", "https://x"))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.logoUrl").value("is not a known field"));
        assertThat(auditCount("RESTAURANT_UPDATED")).isZero();
    }
}
