package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import lk.serveflow.shared.testsupport.TenantIsolationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Tenant-context resolution on every tenant-scoped endpoint (ADR-02, FR-005, FR-007, FR-008, BR-001,
 * BR-003, BR-031, issue #16).
 */
class TenantContextIntegrationTest extends TenantIsolationTest {

    /** Every endpoint of issue #16, for a given tenant id. */
    private List<Function<UUID, MockHttpServletRequestBuilder>> endpoints() {
        return List.of(
            tenant -> get("/api/v1/tenants/{t}/restaurants", tenant),
            tenant -> get("/api/v1/tenants/{t}/branches", tenant),
            tenant -> get("/api/v1/tenants/{t}/branches/{b}", tenant, branchA1),
            tenant -> post("/api/v1/tenants/{t}/branches", tenant)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(createBody())));
    }

    private Map<String, Object> createBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("restaurantId", restaurantA.toString());
        body.put("name", "Negombo");
        body.put("code", "NGB");
        return body;
    }

    private int branchCount() {
        return jdbc.queryForObject("select count(*) from branches", Integer.class);
    }

    @Test
    void otherTenantsOwnerGets404OnEveryEndpoint_FR007() throws Exception {
        int before = branchCount();
        for (Function<UUID, MockHttpServletRequestBuilder> endpoint : endpoints()) {
            assertOtherTenantGets404(endpoint);
        }
        assertThat(branchCount()).isEqualTo(before);
    }

    @Test
    void malformedTenantIdGets404WithTheSameBodyAsAnUnknownTenant() throws Exception {
        for (String tenant : List.of("not-a-uuid", "1-2-3-4-5", "0f8fad5b-d9cb-469f-a165-70867728950")) {
            String malformed = perform(Persona.OWNER_A, get("/api/v1/tenants/" + tenant + "/branches"))
                .andExpect(problem(404, TENANT_NOT_FOUND))
                .andReturn().getResponse().getContentAsString();
            String unknown = perform(Persona.OWNER_A, get("/api/v1/tenants/{t}/branches", UUID.randomUUID()))
                .andReturn().getResponse().getContentAsString();
            assertThat(withoutInstance(malformed)).isEqualTo(withoutInstance(unknown));
        }
    }

    @Test
    void userWithoutAnyMembershipGets404() throws Exception {
        for (Function<UUID, MockHttpServletRequestBuilder> endpoint : endpoints()) {
            perform(Persona.NO_MEMBERSHIP, endpoint.apply(tenantA)).andExpect(problem(404, TENANT_NOT_FOUND));
        }
    }

    @Test
    void superAdminWithoutMembershipGets404_SRS241() throws Exception {
        for (Function<UUID, MockHttpServletRequestBuilder> endpoint : endpoints()) {
            perform(Persona.SUPER_ADMIN, endpoint.apply(tenantA)).andExpect(problem(404, TENANT_NOT_FOUND));
        }
    }

    @Test
    void unknownPathUnderAnotherTenantStillGets404TenantNotFound() throws Exception {
        perform(Persona.OWNER_B, get("/api/v1/tenants/{t}/no-such-endpoint", tenantA))
            .andExpect(problem(404, TENANT_NOT_FOUND));
        perform(Persona.OWNER_A, get("/api/v1/tenants/{t}/no-such-endpoint", tenantA))
            .andExpect(problem(404, "NOT_FOUND"));
    }

    @Test
    void inactiveMembershipGets403_FR008() throws Exception {
        for (Function<UUID, MockHttpServletRequestBuilder> endpoint : endpoints()) {
            perform(Persona.INACTIVE_MEMBER_A, endpoint.apply(tenantA)).andExpect(problem(403, "MEMBERSHIP_INACTIVE"));
        }
    }

    @Test
    void suspendedTenantGets403_BR031() throws Exception {
        perform(Persona.SUSPENDED_TENANT_OWNER, get("/api/v1/tenants/{t}/restaurants", suspendedTenant))
            .andExpect(problem(403, "TENANT_SUSPENDED"));
        perform(Persona.SUSPENDED_TENANT_OWNER, get("/api/v1/tenants/{t}/branches/{b}", suspendedTenant, suspendedBranch))
            .andExpect(problem(403, "TENANT_SUSPENDED"));
    }

    @Test
    void inactiveUserGets403AccountInactive_FR008() throws Exception {
        String token = token(Persona.CASHIER_A1);
        setUserStatus(userId(Persona.CASHIER_A1), "INACTIVE");

        mvc.perform(get("/api/v1/tenants/{t}/branches", tenantA).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(problem(403, "ACCOUNT_INACTIVE"));
    }

    @Test
    void noTokenGets401OnEveryEndpoint() throws Exception {
        for (Function<UUID, MockHttpServletRequestBuilder> endpoint : endpoints()) {
            mvc.perform(endpoint.apply(tenantA))
                .andExpect(problem(401, "UNAUTHORIZED"))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        }
    }

    @Test
    void expiredTokenGets401() throws Exception {
        String token = token(Persona.OWNER_A);
        clock.advance(Duration.ofMinutes(17));   // past the 15-minute expiry plus 60 s clock skew

        mvc.perform(get("/api/v1/tenants/{t}/branches", tenantA).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(problem(401, "UNAUTHORIZED"));
    }

    @Test
    void deactivatingAMembershipTakesEffectOnTheNextRequest_ADR03() throws Exception {
        perform(Persona.MANAGER_A1, get("/api/v1/tenants/{t}/branches", tenantA)).andExpect(status().isOk());

        setMembershipStatus(Persona.MANAGER_A1, "INACTIVE");

        perform(Persona.MANAGER_A1, get("/api/v1/tenants/{t}/branches", tenantA))
            .andExpect(problem(403, "MEMBERSHIP_INACTIVE"));
    }

    @Test
    void suspendingATenantTakesEffectOnTheNextRequest_BR031() throws Exception {
        perform(Persona.OWNER_A, get("/api/v1/tenants/{t}/restaurants", tenantA)).andExpect(status().isOk());

        setTenantStatus(tenantA, "SUSPENDED");

        perform(Persona.OWNER_A, get("/api/v1/tenants/{t}/restaurants", tenantA))
            .andExpect(problem(403, "TENANT_SUSPENDED"));
    }

    @Test
    void roleComesFromTheDatabaseNotTheToken_ADR03() throws Exception {
        performJson(Persona.CASHIER_A1, post("/api/v1/tenants/{t}/branches", tenantA), createBody())
            .andExpect(problem(403, "FORBIDDEN"));

        jdbc.update("update tenant_memberships set role = 'OWNER', all_branches = true where id = ?",
            membershipId(Persona.CASHIER_A1));

        performJson(Persona.CASHIER_A1, post("/api/v1/tenants/{t}/branches", tenantA), createBody())
            .andExpect(status().isCreated());
    }

    @Test
    void responsesNeverContainPasswordOrTokenHashes_NFR008() throws Exception {
        StringBuilder bodies = new StringBuilder();
        for (Function<UUID, MockHttpServletRequestBuilder> endpoint : endpoints()) {
            bodies.append(perform(Persona.OWNER_A, endpoint.apply(tenantA)).andReturn().getResponse().getContentAsString());
            bodies.append(perform(Persona.OWNER_B, endpoint.apply(tenantA)).andReturn().getResponse().getContentAsString());
        }
        List<String> tokenHashes = jdbc.queryForList("select token_hash from refresh_tokens", String.class);
        assertThat(tokenHashes).isNotEmpty();

        String all = bodies.toString();
        assertThat(all).doesNotContain(passwordHash())
            .doesNotContainIgnoringCase("passwordHash").doesNotContainIgnoringCase("password_hash")
            .doesNotContainIgnoringCase("tokenHash").doesNotContainIgnoringCase("token_hash");
        for (String hash : tokenHashes) {
            assertThat(all).doesNotContain(hash);
        }
    }
}
