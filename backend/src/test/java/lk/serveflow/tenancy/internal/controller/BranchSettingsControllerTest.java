package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.shared.testsupport.TenantIsolationTest;
import lk.serveflow.tenancy.api.OrderActivityPort;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;

/**
 * {@code PATCH /api/v1/tenants/{tenantId}/branches/{branchId}} (FR-012, FR-013, FR-073, BR-004, BR-027,
 * FR-068, SRS 2.5, issue #29). Also checks over HTTP that the application's JSON mapper binds absent
 * fields and explicit {@code null} differently ({@code OptionalPatchBindingTest}).
 */
class BranchSettingsControllerTest extends TenantIsolationTest {

    private static final String BRANCH = "/api/v1/tenants/{tenantId}/branches/{branchId}";
    private static final String ACTION = "BRANCH_SETTINGS_CHANGED";

    @MockitoBean
    OrderActivityPort orderActivity;

    private static Map<String, Object> body(Object... keysAndValues) {
        Map<String, Object> body = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            body.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return body;
    }

    private Map<String, Object> branchRow(UUID id) {
        return jdbc.queryForMap("""
            select restaurant_id, name, code, address, phone, email::text as email, timezone, status,
                   service_charge_rate::text as scr, tax_rate::text as tr, qr_ordering_enabled, qr_auto_accept, updated_at
            from branches where id = ?
            """, id);
    }

    private int auditCount() {
        return jdbc.queryForObject("select count(*) from audit_logs where action = ?", Integer.class, ACTION);
    }

    private JsonNode auditDetails() {
        return JSON.readTree(jdbc.queryForObject("select details::text from audit_logs where action = ?", String.class,
            ACTION));
    }

    // ------------------------------------------------------------- isolation

    @Test
    void needsAToken() throws Exception {
        assertNoTokenGets401(tenant -> json(patch(BRANCH, tenant, branchA1), body("taxRate", 0.1)));
        assertThat(branchRow(branchA1).get("tr")).isEqualTo("0.0000");
    }

    @Test
    void anotherTenantGets404() throws Exception {
        assertOtherTenantGets404(tenant -> json(patch(BRANCH, tenant, branchA1), body("name", "Hijacked")));
        assertThat(branchRow(branchA1).get("name")).isEqualTo("A1 Colombo");
    }

    @Test
    void anotherTenantsBranchIs404NotForbidden_FR007() throws Exception {
        assertOtherTenantsBranchGets404((tenant, branch) -> json(patch(BRANCH, tenant, branch), body("name", "X")));
        performJson(Persona.MANAGER_A1, patch(BRANCH, tenantA, branchB1), body("taxRate", 0.1))
            .andExpect(problem(404, BRANCH_NOT_FOUND));
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, UUID.randomUUID()), body("name", "X"))
            .andExpect(problem(404, BRANCH_NOT_FOUND));
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, "not-a-uuid"), body("name", "X"))
            .andExpect(problem(404, BRANCH_NOT_FOUND));
        assertThat(branchRow(branchB1).get("name")).isEqualTo("B1 Galle");
    }

    @Test
    void managerOnAnUnassignedBranchGets403_BR004() throws Exception {
        assertUnassignedBranchGets403((tenant, branch) -> json(patch(BRANCH, tenant, branch), body("taxRate", 0.15)));
        assertThat(branchRow(branchA2).get("tr")).isEqualTo("0.0000");
        assertThat(auditCount()).isZero();
    }

    @Test
    void suspendedTenantAndInactiveMembershipGet403_BR031() throws Exception {
        assertSuspendedTenantGets403(tenant -> json(patch(BRANCH, tenant, suspendedBranch), body("taxRate", 0.1)));
        assertInactiveMembershipGets403(tenant -> json(patch(BRANCH, tenant, branchA1), body("taxRate", 0.1)));
        assertThat(auditCount()).isZero();
    }

    @Test
    void cashierAndKitchenStaffGet403Forbidden_SRS25() throws Exception {
        performJson(Persona.CASHIER_A1, patch(BRANCH, tenantA, branchA1), body("taxRate", 0.1))
            .andExpect(problem(403, FORBIDDEN));
        setMembershipRole(Persona.CASHIER_A1, "KITCHEN_STAFF");
        performJson(Persona.CASHIER_A1, patch(BRANCH, tenantA, branchA1), body("qrAutoAccept", true))
            .andExpect(problem(403, FORBIDDEN));
        // The role check comes first, so the branch's existence is not revealed either.
        performJson(Persona.CASHIER_A1, patch(BRANCH, tenantA, UUID.randomUUID()), body("taxRate", 0.1))
            .andExpect(problem(403, FORBIDDEN));

        assertThat(branchRow(branchA1)).containsEntry("tr", "0.0000").containsEntry("qr_auto_accept", false);
        assertThat(auditCount()).isZero();
    }

    // --------------------------------------------------------------- manager

    @Test
    void managerChangesTheTaxRateOfAnAssignedBranch_FR073() throws Exception {
        performJson(Persona.MANAGER_A1, patch(BRANCH, tenantA, branchA1), body("taxRate", 0.15))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.taxRate").value(0.15));

        assertThat(branchRow(branchA1).get("tr")).isEqualTo("0.1500");
        Map<String, Object> audit = jdbc.queryForMap(
            "select tenant_id, actor_user_id, entity_type, entity_id from audit_logs where action = ?", ACTION);
        assertThat(audit.get("tenant_id")).isEqualTo(tenantA);
        assertThat(audit.get("actor_user_id")).isEqualTo(userId(Persona.MANAGER_A1));
        assertThat(audit.get("entity_type")).isEqualTo("BRANCH");
        assertThat(audit.get("entity_id")).isEqualTo(branchA1);
        JsonNode details = auditDetails();
        assertThat(details.get("branchId").asString()).isEqualTo(branchA1.toString());
        assertThat(details.get("restaurantId").asString()).isEqualTo(restaurantA.toString());
        assertThat(details.get("changes").propertyNames()).containsExactly("taxRate");
        assertThat(details.get("changes").get("taxRate").get("old").asString()).isEqualTo("0.0000");
        assertThat(details.get("changes").get("taxRate").get("new").asString()).isEqualTo("0.1500");
    }

    @Test
    void managerChangesEveryOperationalSetting() throws Exception {
        performJson(Persona.MANAGER_A1, patch(BRANCH, tenantA, branchA1),
                body("serviceChargeRate", 0.1, "taxRate", 0.18, "qrOrderingEnabled", false, "qrAutoAccept", true))
            .andExpect(status().isOk());

        assertThat(branchRow(branchA1))
            .containsEntry("scr", "0.1000").containsEntry("tr", "0.1800")
            .containsEntry("qr_ordering_enabled", false).containsEntry("qr_auto_accept", true);
        assertThat(auditDetails().get("changes").propertyNames())
            .containsExactlyInAnyOrder("serviceChargeRate", "taxRate", "qrOrderingEnabled", "qrAutoAccept");
    }

    @Test
    void managerSendingAnOwnerOnlyFieldGets403AndNothingChanges() throws Exception {
        performJson(Persona.MANAGER_A1, patch(BRANCH, tenantA, branchA1), body("name", "Renamed"))
            .andExpect(problem(403, "BRANCH_FIELD_FORBIDDEN"))
            .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("name")));

        performJson(Persona.MANAGER_A1, patch(BRANCH, tenantA, branchA1), body("taxRate", 0.15, "name", "Renamed"))
            .andExpect(problem(403, "BRANCH_FIELD_FORBIDDEN"));

        Map<String, Object> clear = new HashMap<>();
        clear.put("phone", null);
        performJson(Persona.MANAGER_A1, patch(BRANCH, tenantA, branchA1), clear)
            .andExpect(problem(403, "BRANCH_FIELD_FORBIDDEN"));

        assertThat(branchRow(branchA1)).containsEntry("name", "A1 Colombo").containsEntry("tr", "0.0000");
        assertThat(auditCount()).isZero();
    }

    @Test
    void allBranchesManagerStillCannotChangeOwnerOnlyFields() throws Exception {
        jdbc.update("update tenant_memberships set all_branches = true where id = ?", membershipId(Persona.MANAGER_A1));

        performJson(Persona.MANAGER_A1, patch(BRANCH, tenantA, branchA2), body("taxRate", 0.1)).andExpect(status().isOk());
        performJson(Persona.MANAGER_A1, patch(BRANCH, tenantA, branchA2), body("status", "INACTIVE"))
            .andExpect(problem(403, "BRANCH_FIELD_FORBIDDEN"));
        assertThat(branchRow(branchA2).get("status")).isEqualTo("ACTIVE");
    }

    // ----------------------------------------------------------------- owner

    @Test
    void ownerChangesEveryField() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA2), body(
                "name", " Kandy Lake ", "code", " kdy-1 ", "address", "5 Temple Street", "phone", "+94812345678",
                "email", " Kandy@Example.LK ", "timezone", "Asia/Dubai", "status", "INACTIVE",
                "serviceChargeRate", 0.1, "taxRate", 0.18, "qrOrderingEnabled", false, "qrAutoAccept", true))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", aMapWithSize(13)))
            .andExpect(jsonPath("$.restaurantId").value(restaurantA.toString()))
            .andExpect(jsonPath("$.name").value("Kandy Lake"))
            .andExpect(jsonPath("$.code").value("KDY-1"))
            .andExpect(jsonPath("$.email").value("kandy@example.lk"))
            .andExpect(jsonPath("$.status").value("INACTIVE"));

        assertThat(branchRow(branchA2))
            .containsEntry("name", "Kandy Lake").containsEntry("code", "KDY-1")
            .containsEntry("address", "5 Temple Street").containsEntry("phone", "+94812345678")
            .containsEntry("email", "kandy@example.lk").containsEntry("timezone", "Asia/Dubai")
            .containsEntry("status", "INACTIVE").containsEntry("scr", "0.1000").containsEntry("tr", "0.1800")
            .containsEntry("qr_ordering_enabled", false).containsEntry("qr_auto_accept", true)
            .containsEntry("restaurant_id", restaurantA);
        assertThat(auditCount()).isEqualTo(1);
        assertThat(auditDetails().get("changes").propertyNames()).hasSize(11);
        verify(orderActivity).branchHasOpenOrders(tenantA, branchA2);
    }

    @Test
    void absentPhoneStaysAndNullClearsIt() throws Exception {
        jdbc.update("update branches set phone = '+94112345678' where id = ?", branchA1);

        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("name", "A1 Fort"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.phone").value("+94112345678"));
        assertThat(branchRow(branchA1).get("phone")).isEqualTo("+94112345678");

        Map<String, Object> clear = new HashMap<>();
        clear.put("phone", null);
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), clear)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.phone").doesNotExist());
        assertThat(branchRow(branchA1).get("phone")).isNull();

        JsonNode change = JSON.readTree(jdbc.queryForObject(
            "select details::text from audit_logs where action = ? and details->'changes'->'phone' is not null",
            String.class, ACTION))
            .get("changes").get("phone");
        assertThat(change.get("old").asString()).isEqualTo("+94112345678");
        assertThat(change.get("new").isNull()).isTrue();
    }

    @Test
    void emailIsStoredNormalisedAndCanBeCleared() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("email", "  A1.Colombo@Example.LK "))
            .andExpect(jsonPath("$.email").value("a1.colombo@example.lk"));
        assertThat(branchRow(branchA1).get("email")).isEqualTo("a1.colombo@example.lk");

        // Same address in another case is not a change.
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("email", "A1.COLOMBO@example.lk"))
            .andExpect(status().isOk());
        assertThat(auditCount()).isEqualTo(1);

        Map<String, Object> clear = new HashMap<>();
        clear.put("email", null);
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), clear)
            .andExpect(jsonPath("$.email").doesNotExist());
        assertThat(branchRow(branchA1).get("email")).isNull();
        assertThat(auditCount()).isEqualTo(2);
    }

    @Test
    void codeOfAnotherBranchIs409_FR013() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA2), body("code", " a1 ", "name", "Renamed"))
            .andExpect(problem(409, "BRANCH_CODE_TAKEN"));

        assertThat(branchRow(branchA2)).containsEntry("code", "A2").containsEntry("name", "A2 Kandy");
        assertThat(auditCount()).isZero();
    }

    @Test
    void ownCodeInAnotherCaseIsNotAConflict() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("code", "a1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("A1"));
        assertThat(auditCount()).isZero();
    }

    @Test
    void codeOfAnotherTenantsBranchIsAllowed() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA2), body("code", "B1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("B1"));
    }

    @Test
    void deactivationIsBlockedWhileTheBranchHasOpenOrders() throws Exception {
        when(orderActivity.branchHasOpenOrders(tenantA, branchA1)).thenReturn(true);

        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("status", "INACTIVE", "name", "Closed"))
            .andExpect(problem(409, "BRANCH_HAS_OPEN_ORDERS"));

        assertThat(branchRow(branchA1)).containsEntry("status", "ACTIVE").containsEntry("name", "A1 Colombo");
        assertThat(auditCount()).isZero();
    }

    @Test
    void deactivationIsAllowedWithoutOpenOrdersAndOnlyAskedWhenItDeactivates() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("status", "INACTIVE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("INACTIVE"));
        verify(orderActivity).branchHasOpenOrders(tenantA, branchA1);

        // Already inactive, or reactivating: not a deactivation, so the port is not consulted.
        when(orderActivity.branchHasOpenOrders(any(), any())).thenReturn(true);
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("status", "INACTIVE"))
            .andExpect(status().isOk());
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("status", "ACTIVE"))
            .andExpect(jsonPath("$.status").value("ACTIVE"));
        verify(orderActivity, times(1)).branchHasOpenOrders(any(), any());
        assertThat(auditCount()).isEqualTo(2);
    }

    @Test
    void restaurantIdIsNotAField() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("restaurantId", restaurantB.toString()))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.restaurantId").value("is not a known field"));
        assertThat(branchRow(branchA1).get("restaurant_id")).isEqualTo(restaurantA);
    }

    @Test
    void unknownFieldsAre400() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("taxRate", 0.1, "tenantId", tenantB.toString()))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.tenantId").value("is not a known field"));
        assertThat(branchRow(branchA1).get("tr")).isEqualTo("0.0000");
    }

    @Test
    void explicitNullIsRejectedForFieldsThatCannotBeCleared() throws Exception {
        Map<String, Object> nulls = new HashMap<>();
        for (String field : new String[] {"name", "code", "timezone", "status", "serviceChargeRate", "taxRate",
                "qrOrderingEnabled", "qrAutoAccept"}) {
            nulls.put(field, null);
        }

        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), nulls)
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors", aMapWithSize(8)))
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.code").exists())
            .andExpect(jsonPath("$.errors.taxRate").exists())
            .andExpect(jsonPath("$.errors.qrAutoAccept").exists());

        Map<String, Object> nullName = new HashMap<>();
        nullName.put("name", null);
        performJson(Persona.MANAGER_A1, patch(BRANCH, tenantA, branchA1), nullName)
            .andExpect(problem(400, "VALIDATION_FAILED"));
        assertThat(branchRow(branchA1).get("name")).isEqualTo("A1 Colombo");
    }

    @Test
    void emptyBodyChangesNothingAndWritesNoAudit() throws Exception {
        Timestamp before = (Timestamp) branchRow(branchA1).get("updated_at");

        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), Map.of())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("A1 Colombo"))
            .andExpect(jsonPath("$.code").value("A1"));
        performJson(Persona.MANAGER_A1, patch(BRANCH, tenantA, branchA1), Map.of()).andExpect(status().isOk());

        assertThat(branchRow(branchA1).get("updated_at")).isEqualTo(before);
        assertThat(auditCount()).isZero();
    }

    @Test
    void sameValuesAreANoOp() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body(
                "name", "A1 Colombo", "code", "A1", "timezone", "Asia/Colombo", "status", "ACTIVE",
                "serviceChargeRate", 0, "taxRate", 0.0, "qrOrderingEnabled", true, "qrAutoAccept", false))
            .andExpect(status().isOk());
        assertThat(auditCount()).isZero();
    }

    @Test
    void invalidValuesAre400WithPerFieldErrors() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body(
                "name", " ", "code", "K", "timezone", "+05:30", "serviceChargeRate", 1.5, "taxRate", 0.12345,
                "email", "not-an-email", "phone", "0".repeat(31), "address", "a".repeat(301)))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors", aMapWithSize(8)))
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.code").exists())
            .andExpect(jsonPath("$.errors.timezone").exists())
            .andExpect(jsonPath("$.errors.serviceChargeRate").exists())
            .andExpect(jsonPath("$.errors.taxRate").exists())
            .andExpect(jsonPath("$.errors.email").exists())
            .andExpect(jsonPath("$.errors.phone").exists())
            .andExpect(jsonPath("$.errors.address").exists());

        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("taxRate", "abc"))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.taxRate").value("must be a number"));
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("email", "x@" + "a".repeat(250) + ".lk"))
            .andExpect(jsonPath("$.errors.email").exists());
        assertThat(auditCount()).isZero();
    }

    @Test
    void auditDetailsHoldOnlyIdsAndChanges_FR068() throws Exception {
        performJson(Persona.OWNER_A, patch(BRANCH, tenantA, branchA1), body("name", "A1 Fort", "qrAutoAccept", true))
            .andExpect(status().isOk());

        JsonNode details = auditDetails();
        assertThat(details.propertyNames()).containsExactlyInAnyOrder("tenantId", "branchId", "restaurantId", "changes");
        assertThat(details.get("tenantId").asString()).isEqualTo(tenantA.toString());
        assertThat(details.get("changes").get("name").get("old").asString()).isEqualTo("A1 Colombo");
        assertThat(details.get("changes").get("name").get("new").asString()).isEqualTo("A1 Fort");
        assertThat(details.get("changes").get("qrAutoAccept").get("old").asBoolean()).isFalse();
        assertThat(details.get("changes").get("qrAutoAccept").get("new").asBoolean()).isTrue();
        assertThat(details.toString()).doesNotContain(token(Persona.OWNER_A)).doesNotContain("password");
    }
}
