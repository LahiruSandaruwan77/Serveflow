package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import lk.serveflow.shared.testsupport.TenantIsolationTest;
import lk.serveflow.tenancy.api.OrderActivityPort;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;

/** Tenant settings API (FR-010, FR-072, BR-017, FR-068, SRS 2.5, issue #29). */
class TenantControllerTest extends TenantIsolationTest {

    private static final String TENANT = "/api/v1/tenants/{tenantId}";
    private static final String ACTION = "TENANT_SETTINGS_CHANGED";

    @MockitoBean
    OrderActivityPort orderActivity;

    private Map<String, Object> tenantRow() {
        return jdbc.queryForMap("select name, slug, currency_code, timezone, updated_at from tenants where id = ?", tenantA);
    }

    private int auditCount() {
        return jdbc.queryForObject("select count(*) from audit_logs where action = ?", Integer.class, ACTION);
    }

    private JsonNode auditDetails() {
        return JSON.readTree(jdbc.queryForObject("select details::text from audit_logs where action = ?", String.class,
            ACTION));
    }

    private static Map<String, Object> body(Object... keysAndValues) {
        Map<String, Object> body = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            body.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return body;
    }

    // ------------------------------------------------------------- isolation

    @Test
    void getAndPatchNeedAToken() throws Exception {
        assertNoTokenGets401(tenant -> get(TENANT, tenant));
        assertNoTokenGets401(tenant -> json(patch(TENANT, tenant), body("name", "X")));
        assertThat(tenantRow().get("name")).isEqualTo("Perera Foods");
    }

    @Test
    void anotherTenantGets404() throws Exception {
        assertOtherTenantGets404(tenant -> get(TENANT, tenant));
        assertOtherTenantGets404(tenant -> json(patch(TENANT, tenant), body("name", "Hijacked")));
        assertThat(tenantRow().get("name")).isEqualTo("Perera Foods");
        assertThat(auditCount()).isZero();
    }

    @Test
    void suspendedTenantAndInactiveMembershipGet403_BR031() throws Exception {
        assertSuspendedTenantGets403(tenant -> get(TENANT, tenant));
        assertSuspendedTenantGets403(tenant -> json(patch(TENANT, tenant), body("name", "Reopened")));
        assertInactiveMembershipGets403(tenant -> get(TENANT, tenant));
        assertInactiveMembershipGets403(tenant -> json(patch(TENANT, tenant), body("name", "X")));
        assertThat(auditCount()).isZero();
    }

    // ------------------------------------------------------------------- get

    @Test
    void anyMemberGetsTheTenant_FR010() throws Exception {
        for (Persona persona : new Persona[] {Persona.OWNER_A, Persona.MANAGER_A1, Persona.CASHIER_A1}) {
            perform(persona, get(TENANT, tenantA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(7)))
                .andExpect(jsonPath("$.id").value(tenantA.toString()))
                .andExpect(jsonPath("$.name").value("Perera Foods"))
                .andExpect(jsonPath("$.slug").value("perera-foods"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.currencyCode").value("LKR"))
                .andExpect(jsonPath("$.timezone").value("Asia/Colombo"))
                .andExpect(jsonPath("$.currencyLocked").value(false));
        }
        setMembershipRole(Persona.CASHIER_A1, "KITCHEN_STAFF");
        perform(Persona.CASHIER_A1, get(TENANT, tenantA)).andExpect(status().isOk());
    }

    @Test
    void currencyLockedReflectsThePort_FR072() throws Exception {
        when(orderActivity.tenantHasOrders(tenantA)).thenReturn(true);

        perform(Persona.OWNER_A, get(TENANT, tenantA)).andExpect(jsonPath("$.currencyLocked").value(true));
        verify(orderActivity).tenantHasOrders(tenantA);
    }

    // ----------------------------------------------------------------- patch

    @Test
    void ownerRenamesTheTenantAndTheSlugStays_FR072() throws Exception {
        performJson(Persona.OWNER_A, patch(TENANT, tenantA), body("name", "  Perera Foods and Co  "))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Perera Foods and Co"))
            .andExpect(jsonPath("$.slug").value("perera-foods"));

        assertThat(tenantRow()).containsEntry("name", "Perera Foods and Co").containsEntry("slug", "perera-foods");
        JsonNode details = auditDetails();
        assertThat(details.get("tenantId").asString()).isEqualTo(tenantA.toString());
        assertThat(details.get("changes").get("name").get("old").asString()).isEqualTo("Perera Foods");
        assertThat(details.get("changes").get("name").get("new").asString()).isEqualTo("Perera Foods and Co");
        assertThat(details.get("changes").propertyNames()).containsExactly("name");
    }

    @Test
    void slugIsNotAFieldAndNeverChanges() throws Exception {
        performJson(Persona.OWNER_A, patch(TENANT, tenantA), body("slug", "new-slug"))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.slug").value("is not a known field"));
        assertThat(tenantRow().get("slug")).isEqualTo("perera-foods");
    }

    @Test
    void currencyChangesWhileTheTenantHasNoOrders() throws Exception {
        performJson(Persona.OWNER_A, patch(TENANT, tenantA), body("currencyCode", " usd "))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currencyCode").value("USD"))
            .andExpect(jsonPath("$.currencyLocked").value(false));

        assertThat(tenantRow().get("currency_code")).isEqualTo("USD");
        JsonNode change = auditDetails().get("changes").get("currencyCode");
        assertThat(change.get("old").asString()).isEqualTo("LKR");
        assertThat(change.get("new").asString()).isEqualTo("USD");
    }

    @Test
    void currencyChangeIsBlockedOnceTheTenantHasOrders_FR072() throws Exception {
        when(orderActivity.tenantHasOrders(tenantA)).thenReturn(true);

        performJson(Persona.OWNER_A, patch(TENANT, tenantA), body("name", "Renamed", "currencyCode", "USD"))
            .andExpect(problem(409, "CURRENCY_LOCKED"));

        assertThat(tenantRow()).containsEntry("currency_code", "LKR").containsEntry("name", "Perera Foods");
        assertThat(auditCount()).isZero();
    }

    @Test
    void sendingTheCurrentCurrencyIsNeverBlocked() throws Exception {
        when(orderActivity.tenantHasOrders(tenantA)).thenReturn(true);

        performJson(Persona.OWNER_A, patch(TENANT, tenantA), body("currencyCode", "lkr", "name", "Renamed"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currencyCode").value("LKR"))
            .andExpect(jsonPath("$.currencyLocked").value(true));

        assertThat(auditDetails().get("changes").propertyNames()).containsExactly("name");
    }

    @Test
    void timezoneChangeLeavesExistingBranchesAlone_BR017() throws Exception {
        performJson(Persona.OWNER_A, patch(TENANT, tenantA), body("timezone", "Asia/Dubai"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.timezone").value("Asia/Dubai"));

        List<String> zones = jdbc.queryForList("select timezone from branches where tenant_id = ?", String.class, tenantA);
        assertThat(zones).containsOnly("Asia/Colombo").hasSize(2);

        // It becomes the default for new branches only.
        performJson(Persona.OWNER_A, post("/api/v1/tenants/{tenantId}/branches", tenantA),
            body("restaurantId", restaurantA.toString(), "name", "Dubai Mall", "code", "DXB"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.timezone").value("Asia/Dubai"));
    }

    @Test
    void emptyBodyChangesNothingAndWritesNoAudit() throws Exception {
        Map<String, Object> before = tenantRow();

        performJson(Persona.OWNER_A, patch(TENANT, tenantA), Map.of())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Perera Foods"))
            .andExpect(jsonPath("$.currencyCode").value("LKR"));

        assertThat(tenantRow()).isEqualTo(before);
        assertThat(auditCount()).isZero();
    }

    @Test
    void sameValuesAreANoOp() throws Exception {
        Timestamp before = (Timestamp) tenantRow().get("updated_at");

        performJson(Persona.OWNER_A, patch(TENANT, tenantA),
            body("name", "Perera Foods", "timezone", "Asia/Colombo", "currencyCode", "LKR"))
            .andExpect(status().isOk());

        assertThat(tenantRow().get("updated_at")).isEqualTo(before);
        assertThat(auditCount()).isZero();
    }

    @Test
    void onlyTheOwnerEditsTenantSettings_SRS25() throws Exception {
        performJson(Persona.MANAGER_A1, patch(TENANT, tenantA), body("name", "X")).andExpect(problem(403, FORBIDDEN));
        jdbc.update("update tenant_memberships set all_branches = true where id = ?", membershipId(Persona.MANAGER_A1));
        performJson(Persona.MANAGER_A1, patch(TENANT, tenantA), body("name", "X")).andExpect(problem(403, FORBIDDEN));
        performJson(Persona.CASHIER_A1, patch(TENANT, tenantA), body("name", "X")).andExpect(problem(403, FORBIDDEN));
        setMembershipRole(Persona.CASHIER_A1, "KITCHEN_STAFF");
        performJson(Persona.CASHIER_A1, patch(TENANT, tenantA), body("name", "X")).andExpect(problem(403, FORBIDDEN));

        assertThat(tenantRow().get("name")).isEqualTo("Perera Foods");
        assertThat(auditCount()).isZero();
    }

    @Test
    void invalidValuesAre400WithPerFieldErrors() throws Exception {
        performJson(Persona.OWNER_A, patch(TENANT, tenantA),
            body("name", " ", "currencyCode", "ZZZ", "timezone", "+05:30"))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors", aMapWithSize(3)))
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.currencyCode").exists())
            .andExpect(jsonPath("$.errors.timezone").exists());

        performJson(Persona.OWNER_A, patch(TENANT, tenantA), body("name", "x".repeat(151)))
            .andExpect(jsonPath("$.errors.name").exists());
        assertThat(auditCount()).isZero();
    }

    @Test
    void explicitNullIsRejectedForEveryTenantField() throws Exception {
        Map<String, Object> nulls = new HashMap<>();
        nulls.put("name", null);
        nulls.put("currencyCode", null);
        nulls.put("timezone", null);

        performJson(Persona.OWNER_A, patch(TENANT, tenantA), nulls)
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.currencyCode").exists())
            .andExpect(jsonPath("$.errors.timezone").exists());
        assertThat(tenantRow().get("name")).isEqualTo("Perera Foods");
    }

    @Test
    void unknownFieldsAre400() throws Exception {
        performJson(Persona.OWNER_A, patch(TENANT, tenantA), body("name", "X", "status", "SUSPENDED"))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.status").value("is not a known field"));
        assertThat(tenantRow().get("name")).isEqualTo("Perera Foods");
    }

    @Test
    void auditHasOneRowPerChangeWithNoSecrets_FR068() throws Exception {
        performJson(Persona.OWNER_A, patch(TENANT, tenantA), body("name", "One", "timezone", "Asia/Dubai"))
            .andExpect(status().isOk());

        Map<String, Object> audit = jdbc.queryForMap(
            "select tenant_id, actor_user_id, entity_type, entity_id, ip_address::text as ip from audit_logs where action = ?",
            ACTION);
        assertThat(audit.get("tenant_id")).isEqualTo(tenantA);
        assertThat(audit.get("actor_user_id")).isEqualTo(userId(Persona.OWNER_A));
        assertThat(audit.get("entity_type")).isEqualTo("TENANT");
        assertThat(audit.get("entity_id")).isEqualTo(tenantA);
        assertThat(audit.get("ip")).isNotNull();

        JsonNode details = auditDetails();
        assertThat(details.propertyNames()).containsExactlyInAnyOrder("tenantId", "changes");
        assertThat(details.get("changes").propertyNames()).containsExactlyInAnyOrder("name", "timezone");
        assertThat(details.toString()).doesNotContain(token(Persona.OWNER_A)).doesNotContain("password");

        performJson(Persona.OWNER_A, patch(TENANT, tenantA), body("name", "One")).andExpect(status().isOk());
        assertThat(auditCount()).isEqualTo(1);
    }
}
