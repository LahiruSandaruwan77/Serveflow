package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import lk.serveflow.shared.testsupport.TenantIsolationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** Branches API (FR-006, FR-012, FR-013, BR-004, BR-017, FR-068, issue #16). */
class BranchControllerTest extends TenantIsolationTest {

    private static final String BRANCHES = "/api/v1/tenants/{tenantId}/branches";
    private static final String BRANCH = "/api/v1/tenants/{tenantId}/branches/{branchId}";

    private Map<String, Object> validRequest() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("restaurantId", restaurantA.toString());
        body.put("name", "Kandy City");
        body.put("code", "KDY");
        body.put("address", "5 Temple Street, Kandy");
        body.put("phone", "+94812345678");
        body.put("timezone", "Asia/Colombo");
        body.put("serviceChargeRate", 0.10);
        body.put("taxRate", 0.18);
        return body;
    }

    private int branchCount() {
        return jdbc.queryForObject("select count(*) from branches", Integer.class);
    }

    private int auditCount() {
        return jdbc.queryForObject("select count(*) from audit_logs where action = 'BRANCH_CREATED'", Integer.class);
    }

    // ------------------------------------------------------------------ list

    @Test
    void ownerListsEveryBranchOfTheTenantOrderedByName() throws Exception {
        perform(Persona.OWNER_A, get(BRANCHES, tenantA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", contains(branchA1.toString(), branchA2.toString())))
            .andExpect(jsonPath("$[*].code", contains("A1", "A2")));
    }

    @Test
    void restrictedManagerListsOnlyAssignedBranches_BR004() throws Exception {
        perform(Persona.MANAGER_A1, get(BRANCHES, tenantA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", contains(branchA1.toString())));
        perform(Persona.CASHIER_A1, get(BRANCHES, tenantA))
            .andExpect(jsonPath("$[*].id", contains(branchA1.toString())));
    }

    @Test
    void listNeverIncludesAnotherTenantsBranches() throws Exception {
        perform(Persona.OWNER_B, get(BRANCHES, tenantB))
            .andExpect(jsonPath("$[*].id", contains(branchB1.toString())));
    }

    @Test
    void restrictedMemberWithoutAssignmentsGetsAnEmptyList() throws Exception {
        jdbc.update("delete from branch_memberships where membership_id = ?", membershipId(Persona.CASHIER_A1));

        perform(Persona.CASHIER_A1, get(BRANCHES, tenantA))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", empty()));
    }

    @Test
    void allBranchesManagerListsEveryBranch() throws Exception {
        jdbc.update("update tenant_memberships set all_branches = true where id = ?", membershipId(Persona.MANAGER_A1));

        perform(Persona.MANAGER_A1, get(BRANCHES, tenantA))
            .andExpect(jsonPath("$[*].id", contains(branchA1.toString(), branchA2.toString())));
    }

    // ---------------------------------------------------------------- detail

    @Test
    void returnsTheBranchWithOnlyPublicFields() throws Exception {
        jdbc.update("update branches set email = 'a1@example.lk' where id = ?", branchA1);

        perform(Persona.OWNER_A, get(BRANCH, tenantA, branchA1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", aMapWithSize(13)))
            .andExpect(jsonPath("$.email").value("a1@example.lk"))
            .andExpect(jsonPath("$.id").value(branchA1.toString()))
            .andExpect(jsonPath("$.restaurantId").value(restaurantA.toString()))
            .andExpect(jsonPath("$.name").value("A1 Colombo"))
            .andExpect(jsonPath("$.code").value("A1"))
            .andExpect(jsonPath("$.timezone").value("Asia/Colombo"))
            .andExpect(jsonPath("$.serviceChargeRate").value(0.0))
            .andExpect(jsonPath("$.taxRate").value(0.0))
            .andExpect(jsonPath("$.qrOrderingEnabled").value(true))
            .andExpect(jsonPath("$.qrAutoAccept").value(false))
            .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void restrictedManagerGetsAssignedBranchButNotOthers_BR004() throws Exception {
        perform(Persona.MANAGER_A1, get(BRANCH, tenantA, branchA1)).andExpect(status().isOk());
        assertUnassignedBranchGets403((tenant, branch) -> get(BRANCH, tenant, branch));
        perform(Persona.CASHIER_A1, get(BRANCH, tenantA, branchA2)).andExpect(problem(403, BRANCH_FORBIDDEN));
    }

    @Test
    void ownerGetsEveryBranchOfTheTenant() throws Exception {
        perform(Persona.OWNER_A, get(BRANCH, tenantA, branchA2)).andExpect(status().isOk());
    }

    @Test
    void anotherTenantsBranchIs404NotForbidden_FR007() throws Exception {
        assertOtherTenantsBranchGets404((tenant, branch) -> get(BRANCH, tenant, branch));
        // A restricted member must not learn that it exists either.
        perform(Persona.MANAGER_A1, get(BRANCH, tenantA, branchB1)).andExpect(problem(404, BRANCH_NOT_FOUND));
    }

    @Test
    void unknownOrMalformedBranchIdIs404() throws Exception {
        perform(Persona.OWNER_A, get(BRANCH, tenantA, UUID.randomUUID())).andExpect(problem(404, BRANCH_NOT_FOUND));
        perform(Persona.OWNER_A, get(BRANCH, tenantA, "not-a-uuid")).andExpect(problem(404, BRANCH_NOT_FOUND));
    }

    // ---------------------------------------------------------------- create

    @Test
    void ownerCreatesABranch_FR012() throws Exception {
        String body = performJson(Persona.OWNER_A, post(BRANCHES, tenantA), validRequest())
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$", aMapWithSize(13)))
            .andExpect(jsonPath("$.restaurantId").value(restaurantA.toString()))
            .andExpect(jsonPath("$.name").value("Kandy City"))
            .andExpect(jsonPath("$.code").value("KDY"))
            .andExpect(jsonPath("$.address").value("5 Temple Street, Kandy"))
            .andExpect(jsonPath("$.phone").value("+94812345678"))
            .andExpect(jsonPath("$.timezone").value("Asia/Colombo"))
            .andExpect(jsonPath("$.serviceChargeRate").value(0.1))
            .andExpect(jsonPath("$.taxRate").value(0.18))
            .andExpect(jsonPath("$.qrOrderingEnabled").value(true))
            .andExpect(jsonPath("$.qrAutoAccept").value(false))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(JSON.readTree(body).get("id").asString());

        Map<String, Object> row = jdbc.queryForMap(
            "select tenant_id, code, service_charge_rate::text as scr, tax_rate::text as tr from branches where id = ?", id);
        assertThat(row.get("tenant_id")).isEqualTo(tenantA);
        assertThat(row.get("scr")).isEqualTo("0.1000");
        assertThat(row.get("tr")).isEqualTo("0.1800");

        perform(Persona.OWNER_A, get(BRANCH, tenantA, id)).andExpect(status().isOk());
    }

    @Test
    void createWritesABranchCreatedAuditEntry_FR068() throws Exception {
        String body = performJson(Persona.OWNER_A, post(BRANCHES, tenantA), validRequest())
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(JSON.readTree(body).get("id").asString());

        Map<String, Object> audit = jdbc.queryForMap("""
            select tenant_id, actor_user_id, entity_type, entity_id, details->>'branchId' as branch_id
            from audit_logs where action = 'BRANCH_CREATED'
            """);
        assertThat(audit.get("tenant_id")).isEqualTo(tenantA);
        assertThat(audit.get("actor_user_id")).isEqualTo(userId(Persona.OWNER_A));
        assertThat(audit.get("entity_type")).isEqualTo("BRANCH");
        assertThat(audit.get("entity_id")).isEqualTo(id);
        assertThat(audit.get("branch_id")).isEqualTo(id.toString());
    }

    @Test
    void optionalFieldsDefaultToTenantTimezoneAndZeroRates_BR017() throws Exception {
        jdbc.update("update tenants set timezone = 'Asia/Dubai' where id = ?", tenantA);
        Map<String, Object> body = validRequest();
        body.remove("timezone");
        body.remove("serviceChargeRate");
        body.put("taxRate", null);
        body.put("address", "   ");

        performJson(Persona.OWNER_A, post(BRANCHES, tenantA), body)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.timezone").value("Asia/Dubai"))
            .andExpect(jsonPath("$.serviceChargeRate").value(0.0))
            .andExpect(jsonPath("$.taxRate").value(0.0))
            .andExpect(jsonPath("$.address").doesNotExist());
    }

    @Test
    void codeIsTrimmedAndUpperCased() throws Exception {
        Map<String, Object> body = validRequest();
        body.put("code", "  kdy-2 ");

        performJson(Persona.OWNER_A, post(BRANCHES, tenantA), body)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value("KDY-2"));
    }

    @Test
    void cashierAndManagerCannotCreateBranches_SRS25() throws Exception {
        performJson(Persona.CASHIER_A1, post(BRANCHES, tenantA), validRequest()).andExpect(problem(403, "FORBIDDEN"));
        performJson(Persona.MANAGER_A1, post(BRANCHES, tenantA), validRequest()).andExpect(problem(403, "FORBIDDEN"));
        jdbc.update("update tenant_memberships set all_branches = true where id = ?", membershipId(Persona.MANAGER_A1));
        performJson(Persona.MANAGER_A1, post(BRANCHES, tenantA), validRequest()).andExpect(problem(403, "FORBIDDEN"));

        assertThat(branchCount()).isEqualTo(4);
        assertThat(auditCount()).isZero();
    }

    @Test
    void otherTenantsRestaurantIs404AndNothingIsCreated_FR007() throws Exception {
        Map<String, Object> body = validRequest();
        body.put("restaurantId", restaurantB.toString());
        int before = branchCount();

        performJson(Persona.OWNER_A, post(BRANCHES, tenantA), body).andExpect(problem(404, "RESTAURANT_NOT_FOUND"));

        assertThat(branchCount()).isEqualTo(before);
        assertThat(auditCount()).isZero();
    }

    @Test
    void unknownRestaurantGetsTheSameBodyAsAnotherTenantsRestaurant() throws Exception {
        Map<String, Object> other = validRequest();
        other.put("restaurantId", restaurantB.toString());
        Map<String, Object> unknown = validRequest();
        unknown.put("restaurantId", UUID.randomUUID().toString());

        String a = performJson(Persona.OWNER_A, post(BRANCHES, tenantA), other).andReturn().getResponse().getContentAsString();
        String b = performJson(Persona.OWNER_A, post(BRANCHES, tenantA), unknown).andReturn().getResponse().getContentAsString();

        assertThat(withoutInstance(a)).isEqualTo(withoutInstance(b));
    }

    @Test
    void duplicateCodeInTheTenantIs409_FR013() throws Exception {
        Map<String, Object> body = validRequest();
        body.put("code", " a1 ");   // A1 exists; compared after trimming and upper-casing

        performJson(Persona.OWNER_A, post(BRANCHES, tenantA), body).andExpect(problem(409, "BRANCH_CODE_TAKEN"));
        assertThat(auditCount()).isZero();
    }

    @Test
    void sameCodeIsAllowedInAnotherTenant() throws Exception {
        Map<String, Object> body = validRequest();
        body.put("restaurantId", restaurantB.toString());
        body.put("code", "A1");

        performJson(Persona.OWNER_B, post(BRANCHES, tenantB), body).andExpect(status().isCreated());
    }

    @Test
    void concurrentCreatesWithTheSameCodeLetExactlyOneSucceed() throws Exception {
        String token = token(Persona.OWNER_A);
        String json = JSON.writeValueAsString(validRequest());
        int threads = 2;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            Callable<Integer> create = () -> {
                start.await();
                return mvc.perform(post(BRANCHES, tenantA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                    .andReturn().getResponse().getStatus();
            };
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                results.add(pool.submit(create));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get(30, TimeUnit.SECONDS));
            }
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("select count(*) from branches where code = 'KDY'", Integer.class)).isEqualTo(1);
        assertThat(auditCount()).isEqualTo(1);
    }

    @Test
    void invalidFieldsAre400WithPerFieldErrors() throws Exception {
        Map<String, Object> body = validRequest();
        body.put("code", "K");
        body.put("timezone", "+05:30");
        body.put("serviceChargeRate", 1.5);
        body.put("taxRate", 0.12345);
        body.put("name", " ");
        body.remove("restaurantId");

        performJson(Persona.OWNER_A, post(BRANCHES, tenantA), body)
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.code").exists())
            .andExpect(jsonPath("$.errors.timezone").exists())
            .andExpect(jsonPath("$.errors.serviceChargeRate").exists())
            .andExpect(jsonPath("$.errors.taxRate").exists())
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.restaurantId").exists());
        assertThat(branchCount()).isEqualTo(4);
    }

    @Test
    void tenantIdInTheBodyIsRejectedNotUsed() throws Exception {
        Map<String, Object> body = validRequest();
        body.put("tenantId", tenantB.toString());

        performJson(Persona.OWNER_A, post(BRANCHES, tenantA), body)
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.tenantId").value("is not a known field"));
    }
}
