package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;

/**
 * {@code POST /api/v1/tenants/{tenantId}/invitations} (FR-015–FR-017, FR-074, BR-004, BR-036, SRS 2.5,
 * issue #31), and the tenant-isolation checks for every tenant-scoped invitation endpoint.
 */
class InvitationIssueTest extends InvitationTestSupport {

    // ------------------------------------------------- isolation, all endpoints

    @Test
    void everyEndpointNeedsAToken() throws Exception {
        UUID id = issuedCashier(KAMAL).id();
        assertNoTokenGets401(tenant -> json(post(INVITATIONS, tenant), invite("x@example.lk", "CASHIER", branchA1)));
        assertNoTokenGets401(tenant -> get(INVITATIONS, tenant));
        assertNoTokenGets401(tenant -> post(RESEND, tenant, id));
        assertNoTokenGets401(tenant -> post(REVOKE, tenant, id));
        assertThat(count("select count(*) from user_invitations")).isEqualTo(1);
        assertThat(storedStatus(id)).isEqualTo("PENDING");
    }

    @Test
    void anotherTenantGets404OnEveryEndpoint_BR001() throws Exception {
        UUID id = issuedCashier(KAMAL).id();
        assertOtherTenantGets404(tenant -> json(post(INVITATIONS, tenant), invite("x@example.lk", "CASHIER", branchA1)));
        assertOtherTenantGets404(tenant -> get(INVITATIONS, tenant));
        assertOtherTenantGets404(tenant -> post(RESEND, tenant, id));
        assertOtherTenantGets404(tenant -> post(REVOKE, tenant, id));
        assertThat(count("select count(*) from user_invitations")).isEqualTo(1);
        assertThat(storedStatus(id)).isEqualTo("PENDING");
    }

    @Test
    void anotherTenantsInvitationIdIs404InTheirOwnTenant_FR007() throws Exception {
        UUID id = issuedCashier(KAMAL).id();
        perform(Persona.OWNER_B, post(RESEND, tenantB, id)).andExpect(problem(404, "INVITATION_NOT_FOUND"));
        perform(Persona.OWNER_B, post(REVOKE, tenantB, id)).andExpect(problem(404, "INVITATION_NOT_FOUND"));
        perform(Persona.OWNER_A, post(REVOKE, tenantA, UUID.randomUUID())).andExpect(problem(404, "INVITATION_NOT_FOUND"));
        perform(Persona.OWNER_A, post(RESEND, tenantA, "not-a-uuid")).andExpect(problem(404, "INVITATION_NOT_FOUND"));
        assertThat(storedStatus(id)).isEqualTo("PENDING");
    }

    @Test
    void cashierAndKitchenStaffGet403OnEveryEndpoint_SRS25() throws Exception {
        UUID id = issuedCashier(KAMAL).id();
        assertCashierAndKitchenStaffGet403(tenant -> json(post(INVITATIONS, tenant), invite("x@example.lk", "CASHIER", branchA1)));
        assertCashierAndKitchenStaffGet403(tenant -> get(INVITATIONS, tenant));
        assertCashierAndKitchenStaffGet403(tenant -> post(RESEND, tenant, id));
        assertCashierAndKitchenStaffGet403(tenant -> post(REVOKE, tenant, id));
        assertThat(count("select count(*) from user_invitations")).isEqualTo(1);
        assertThat(storedStatus(id)).isEqualTo("PENDING");
    }

    @Test
    void suspendedTenantAndInactiveMembershipGet403OnEveryEndpoint_BR031() throws Exception {
        UUID id = issuedCashier(KAMAL).id();
        assertSuspendedTenantGets403(tenant -> json(post(INVITATIONS, tenant), invite("x@example.lk", "CASHIER", suspendedBranch)));
        assertSuspendedTenantGets403(tenant -> get(INVITATIONS, tenant));
        assertSuspendedTenantGets403(tenant -> post(RESEND, tenant, UUID.randomUUID()));
        assertSuspendedTenantGets403(tenant -> post(REVOKE, tenant, UUID.randomUUID()));
        assertInactiveMembershipGets403(tenant -> json(post(INVITATIONS, tenant), invite("x@example.lk", "CASHIER", branchA1)));
        assertInactiveMembershipGets403(tenant -> get(INVITATIONS, tenant));
        assertInactiveMembershipGets403(tenant -> post(RESEND, tenant, id));
        assertInactiveMembershipGets403(tenant -> post(REVOKE, tenant, id));
        assertThat(count("select count(*) from user_invitations")).isEqualTo(1);
        assertThat(storedStatus(id)).isEqualTo("PENDING");
    }

    // ---------------------------------------------------------------- issue

    @Test
    void ownerIssuesAnInvitation_FR074() throws Exception {
        Instant now = clock.instant();
        Issued issued = issued(Persona.OWNER_A, invite(" Kamal@Example.LK ", "CASHIER", branchA1, branchA2));

        JsonNode json = issued.json();
        assertThat(json.get("email").asString()).isEqualTo(KAMAL);
        assertThat(json.get("role").asString()).isEqualTo("CASHIER");
        assertThat(json.get("allBranches").asBoolean()).isFalse();
        assertThat(json.get("branchIds").values()).extracting(JsonNode::asString)
            .containsExactlyInAnyOrder(branchA1.toString(), branchA2.toString());
        assertThat(json.get("status").asString()).isEqualTo("PENDING");
        assertThat(Instant.parse(json.get("expiresAt").asString())).isEqualTo(now.plus(Duration.ofHours(72)));
        assertThat(json.propertyNames()).containsExactlyInAnyOrder(
            "id", "email", "role", "allBranches", "branchIds", "status", "expiresAt", "inviteUrl");
        assertThat(issued.token()).hasSize(43).matches("[A-Za-z0-9_-]+");

        Map<String, Object> row = jdbc.queryForMap("""
            select tenant_id, email::text as email, role, all_branches, branch_ids::text as branch_ids, token_hash,
                   invited_by, status, expires_at, accepted_at
            from user_invitations where id = ?""", issued.id());
        assertThat(row.get("tenant_id")).isEqualTo(tenantA);
        assertThat(row.get("email")).isEqualTo(KAMAL);
        assertThat(row.get("all_branches")).isEqualTo(false);
        assertThat((String) row.get("branch_ids")).contains(branchA1.toString()).contains(branchA2.toString());
        assertThat(row.get("token_hash")).isEqualTo(sha256Hex(issued.token())).isNotEqualTo(issued.token());
        assertThat(row.get("invited_by")).isEqualTo(userId(Persona.OWNER_A));
        assertThat(row.get("status")).isEqualTo("PENDING");
        assertThat(row.get("accepted_at")).isNull();
    }

    @Test
    void issueIsAudited_FR068() throws Exception {
        Issued issued = issuedCashier(KAMAL);

        assertThat(auditRow(ISSUED)).containsEntry("tenant_id", tenantA)
            .containsEntry("actor_user_id", userId(Persona.OWNER_A))
            .containsEntry("entity_type", "INVITATION")
            .containsEntry("entity_id", issued.id());
        JsonNode details = auditDetails(ISSUED);
        assertThat(details.get("email").asString()).isEqualTo(KAMAL);
        assertThat(details.get("role").asString()).isEqualTo("CASHIER");
        assertThat(details.get("allBranches").asBoolean()).isFalse();
        assertThat(details.get("branchIds").get(0).asString()).isEqualTo(branchA1.toString());
        assertThat(details.get("expiresAt").asString()).isEqualTo(issued.json().get("expiresAt").asString());
        String text = details.toString();
        assertThat(text).doesNotContain(issued.token()).doesNotContain(sha256Hex(issued.token()))
            .doesNotContain("inviteUrl").doesNotContain(URL_PREFIX);
    }

    @Test
    void ownerRoleAlwaysHasAllBranches_BR004() throws Exception {
        Issued issued = issued(Persona.OWNER_A, invite("partner@example.lk", "OWNER", branchA1));

        assertThat(issued.json().get("allBranches").asBoolean()).isTrue();
        assertThat(issued.json().get("branchIds").isEmpty()).isTrue();
        assertThat(jdbc.queryForMap("select all_branches, branch_ids::text as b from user_invitations where id = ?",
            issued.id())).containsEntry("all_branches", true).containsEntry("b", "[]");

        // No branch list is needed for an OWNER.
        issued(Persona.OWNER_A, body("email", "partner2@example.lk", "role", "OWNER"));
    }

    @Test
    void allBranchesIgnoresTheBranchList() throws Exception {
        Issued issued = issued(Persona.OWNER_A,
            body("email", KAMAL, "role", "MANAGER", "allBranches", true, "branchIds", List.of(UUID.randomUUID())));
        assertThat(issued.json().get("allBranches").asBoolean()).isTrue();
        assertThat(issued.json().get("branchIds").isEmpty()).isTrue();
    }

    @Test
    void invalidFieldsAre400WithPerFieldErrors() throws Exception {
        issue(Persona.OWNER_A, invite("not-an-email", "CASHIER", branchA1))
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.email").exists());
        issue(Persona.OWNER_A, invite(KAMAL, "WAITER", branchA1))
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.role").exists());
        issue(Persona.OWNER_A, body("email", KAMAL, "branchIds", List.of(branchA1)))
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.role").exists());
        issue(Persona.OWNER_A, body("email", KAMAL, "role", "CASHIER", "allBranches", false))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.branchIds").value("must contain at least one branch when allBranches is false"));
        issue(Persona.OWNER_A, invite(KAMAL, "CASHIER"))
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.branchIds").exists());
        issue(Persona.OWNER_A, invite(KAMAL, "CASHIER", branchA1, branchA1))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.branchIds").value("must not contain duplicates"));
        issue(Persona.OWNER_A, body("email", KAMAL, "role", "CASHIER", "branchIds", List.of("nope")))
            .andExpect(problem(400, "VALIDATION_FAILED"));
        Map<String, Object> unknownField = invite(KAMAL, "CASHIER", branchA1);
        unknownField.put("tenantId", tenantB);
        issue(Persona.OWNER_A, unknownField)
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.tenantId").exists());

        assertThat(count("select count(*) from user_invitations")).isZero();
        assertThat(auditCount(ISSUED)).isZero();
    }

    @Test
    void unknownInactiveOrForeignBranchesAre422_FR007() throws Exception {
        UUID inactive = insertBranch(tenantA, restaurantA, "A3 Galle", "A3");
        setBranchStatus(inactive, "INACTIVE");

        for (UUID branch : List.of(branchB1, inactive, UUID.randomUUID())) {
            issue(Persona.OWNER_A, invite(KAMAL, "CASHIER", branchA1, branch))
                .andExpect(problem(422, "BRANCH_NOT_FOUND"));
        }
        // Existence is checked before access: a manager naming another tenant's branch also gets 422.
        issue(Persona.MANAGER_A1, invite(KAMAL, "CASHIER", branchB1)).andExpect(problem(422, "BRANCH_NOT_FOUND"));
        assertThat(count("select count(*) from user_invitations")).isZero();
    }

    // -------------------------------------------------------------- manager

    @Test
    void managerInvitesStaffIntoTheirOwnBranches_SRS25() throws Exception {
        Issued cashier = issued(Persona.MANAGER_A1, invite(KAMAL, "CASHIER", branchA1));
        assertThat(cashier.json().get("role").asString()).isEqualTo("CASHIER");
        issued(Persona.MANAGER_A1, invite("cook@example.lk", "KITCHEN_STAFF", branchA1));
        assertThat(jdbc.queryForObject("select invited_by from user_invitations where id = ?", UUID.class, cashier.id()))
            .isEqualTo(userId(Persona.MANAGER_A1));
    }

    @Test
    void managerCannotInviteBeyondTheirBranches_BR004() throws Exception {
        issue(Persona.MANAGER_A1, invite(KAMAL, "CASHIER", branchA2)).andExpect(problem(403, BRANCH_FORBIDDEN));
        issue(Persona.MANAGER_A1, invite(KAMAL, "CASHIER", branchA1, branchA2)).andExpect(problem(403, BRANCH_FORBIDDEN));
        issue(Persona.MANAGER_A1, inviteAllBranches(KAMAL, "CASHIER")).andExpect(problem(403, BRANCH_FORBIDDEN));
        assertThat(count("select count(*) from user_invitations")).isZero();
    }

    @Test
    void managerCannotInviteOwnersOrManagers_SRS25() throws Exception {
        issue(Persona.MANAGER_A1, invite(KAMAL, "MANAGER", branchA1)).andExpect(problem(403, "ROLE_NOT_ALLOWED"));
        issue(Persona.MANAGER_A1, invite(KAMAL, "OWNER", branchA1)).andExpect(problem(403, "ROLE_NOT_ALLOWED"));
        issue(Persona.MANAGER_A1, inviteAllBranches(KAMAL, "OWNER")).andExpect(problem(403, "ROLE_NOT_ALLOWED"));
        assertThat(count("select count(*) from user_invitations")).isZero();
    }

    @Test
    void managerWithAllBranchesMayInviteToAllBranches() throws Exception {
        Member manager = createMember("manager.all@example.lk", tenantA, "MANAGER", true, "ACTIVE");
        String token = login(manager.email()).accessToken();

        mvc.perform(json(post(INVITATIONS, tenantA), inviteAllBranches(KAMAL, "KITCHEN_STAFF"))
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.allBranches").value(true));
        mvc.perform(json(post(INVITATIONS, tenantA), invite("other@example.lk", "MANAGER", branchA1))
                .header("Authorization", "Bearer " + token))
            .andExpect(problem(403, "ROLE_NOT_ALLOWED"));
    }

    // ----------------------------------------------------------- BR-036 issue

    @Test
    void issueToAnExistingActiveMemberIs409_BR036() throws Exception {
        issue(Persona.OWNER_A, invite(" CASHIER.A1@example.lk", "CASHIER", branchA1))
            .andExpect(problem(409, "ALREADY_A_MEMBER"));
        issue(Persona.OWNER_A, invite(Persona.MANAGER_A1.email, "CASHIER", branchA1))
            .andExpect(problem(409, "ALREADY_A_MEMBER"));
        assertThat(count("select count(*) from user_invitations")).isZero();
    }

    @Test
    void anInactiveMembershipOrAnotherTenantsMemberMayBeInvited_D9() throws Exception {
        issued(Persona.OWNER_A, invite(Persona.INACTIVE_MEMBER_A.email, "CASHIER", branchA1));
        issued(Persona.OWNER_A, invite(Persona.OWNER_B.email, "CASHIER", branchA1));
    }

    @Test
    void emailCaseDifferencesHitTheSamePendingInvitation() throws Exception {
        Issued first = issued(Persona.OWNER_A, invite("KAMAL@Example.lk", "CASHIER", branchA1));

        issue(Persona.OWNER_A, invite("kamal@example.lk", "KITCHEN_STAFF", branchA1))
            .andExpect(problem(409, "INVITATION_PENDING"));
        issue(Persona.MANAGER_A1, invite(" Kamal@EXAMPLE.LK ", "CASHIER", branchA1))
            .andExpect(problem(409, "INVITATION_PENDING"));

        assertThat(count("select count(*) from user_invitations")).isEqualTo(1);
        assertThat(storedStatus(first.id())).isEqualTo("PENDING");
    }

    @Test
    void reissueAfterExpiryWhileTheOldRowIsStillPending_BR036() throws Exception {
        Issued old = issuedCashier(KAMAL);
        expire(old.id());
        assertThat(storedStatus(old.id())).isEqualTo("PENDING");

        Issued fresh = issued(Persona.OWNER_A, invite(KAMAL, "KITCHEN_STAFF", branchA2));

        assertThat(fresh.id()).isNotEqualTo(old.id());
        assertThat(storedStatus(old.id())).isEqualTo("EXPIRED");
        assertThat(storedStatus(fresh.id())).isEqualTo("PENDING");
        assertThat(count("select count(*) from user_invitations where status = 'PENDING'")).isEqualTo(1);
        // The automatic PENDING → EXPIRED update is not an audited action.
        assertThat(auditCount(ISSUED)).isEqualTo(2);
        assertThat(count("select count(*) from audit_logs where action <> 'LOGIN_SUCCEEDED'")).isEqualTo(2);
        preview(old.token()).andExpect(problem(410, "INVITATION_NOT_ACTIVE"));
        preview(fresh.token()).andExpect(status().isOk());
    }

    /** Real threads, committed for real: the partial unique index decides, never two open rows. */
    @Test
    void twoConcurrentIssuesForTheSameEmail_BR036() throws Exception {
        String owner = token(Persona.OWNER_A);
        String manager = token(Persona.MANAGER_A1);
        for (int round = 0; round < 5; round++) {
            String email = "race" + round + "@example.lk";
            List<MockHttpServletResponse> responses = concurrently(
                () -> mvc.perform(json(post(INVITATIONS, tenantA), invite(email, "CASHIER", branchA1))
                    .header("Authorization", "Bearer " + owner)).andReturn().getResponse(),
                () -> mvc.perform(json(post(INVITATIONS, tenantA), invite(email.toUpperCase(), "KITCHEN_STAFF", branchA1))
                    .header("Authorization", "Bearer " + manager)).andReturn().getResponse());

            assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(201, 409);
            MockHttpServletResponse conflict = responses.stream().filter(r -> r.getStatus() == 409).findFirst().orElseThrow();
            assertThat(JSON.readTree(conflict.getContentAsString()).get("code").asString()).isEqualTo("INVITATION_PENDING");
            assertThat(count("select count(*) from user_invitations where email = ?", email)).isEqualTo(1);
        }
        assertThat(auditCount(ISSUED)).isEqualTo(5);
    }

    @Test
    void invitationsOfOtherTenantsDoNotBlock() throws Exception {
        issuedCashier(KAMAL);
        performJson(Persona.OWNER_B, post(INVITATIONS, tenantB), invite(KAMAL, "CASHIER", branchB1))
            .andExpect(status().isCreated());
        assertThat(count("select count(*) from user_invitations where status = 'PENDING'")).isEqualTo(2);
    }

    static String sha256Hex(String value) throws Exception {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII)));
    }
}
