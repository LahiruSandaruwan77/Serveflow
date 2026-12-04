package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;

/**
 * {@code GET /api/v1/invitations/{token}} and {@code POST /api/v1/invitations/{token}/accept}
 * (FR-074, BR-036, UC-10, NFR-001, NFR-002, decision D9, issue #31).
 */
class InvitationAcceptTest extends InvitationTestSupport {

    private Map<String, Object> membershipRow(UUID userId, UUID tenantId) {
        return jdbc.queryForMap("select id, role, all_branches, status from tenant_memberships where user_id = ? "
            + "and tenant_id = ?", userId, tenantId);
    }

    private UUID userIdOf(String email) {
        return jdbc.queryForObject("select id from users where email = ?", UUID.class, email);
    }

    private int users(String email) {
        return count("select count(*) from users where email = ?", email);
    }

    // --------------------------------------------------------------- preview

    @Test
    void previewForANewEmail() throws Exception {
        Issued issued = issuedCashier(KAMAL);

        String body = preview(issued.token()).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        JsonNode json = JSON.readTree(body);
        assertThat(json.propertyNames()).containsExactlyInAnyOrder("tenantName", "email", "role", "accountExists",
            "expiresAt");
        assertThat(json.get("tenantName").asString()).isEqualTo("Perera Foods");
        assertThat(json.get("email").asString()).isEqualTo(KAMAL);
        assertThat(json.get("role").asString()).isEqualTo("CASHIER");
        assertThat(json.get("accountExists").asBoolean()).isFalse();
        assertThat(json.get("expiresAt").asString()).isEqualTo(issued.json().get("expiresAt").asString());
        assertThat(body).doesNotContain(issued.token());
    }

    @Test
    void previewForAnEmailWithAnAccount() throws Exception {
        Issued issued = issued(Persona.OWNER_A, invite(Persona.OWNER_B.email.toUpperCase(), "CASHIER", branchA1));
        preview(issued.token()).andExpect(status().isOk()).andExpect(jsonPath("$.accountExists").value(true));
    }

    @Test
    void previewOfAnExpiredInvitationIs410AndChangesNothing_BR036() throws Exception {
        Issued issued = issuedCashier(KAMAL);
        expire(issued.id());

        preview(issued.token()).andExpect(problem(410, "INVITATION_EXPIRED"));
        assertThat(storedStatus(issued.id())).isEqualTo("PENDING");
    }

    @Test
    void previewOfARevokedOrAcceptedInvitationIs410() throws Exception {
        Issued revoked = issuedCashier("revoked@example.lk");
        perform(Persona.OWNER_A, post(REVOKE, tenantA, revoked.id())).andExpect(status().isNoContent());
        Issued accepted = issuedCashier(KAMAL);
        acceptAnonymously(accepted.token(), newAccount()).andExpect(status().isCreated());

        preview(revoked.token()).andExpect(problem(410, "INVITATION_NOT_ACTIVE"));
        preview(accepted.token()).andExpect(problem(410, "INVITATION_NOT_ACTIVE"));
    }

    @Test
    void unknownOrMalformedTokensAre404AndNeverEchoed() throws Exception {
        String unknown = "A".repeat(43);
        for (String token : List.of(unknown, "not-a-token", "A".repeat(44), "A".repeat(42) + "=", "x+y")) {
            String previewBody = preview(token).andExpect(problem(404, "INVITATION_NOT_FOUND"))
                .andReturn().getResponse().getContentAsString();
            String acceptBody = acceptAnonymously(token, newAccount()).andExpect(problem(404, "INVITATION_NOT_FOUND"))
                .andReturn().getResponse().getContentAsString();
            assertThat(previewBody).as("token %s", token).doesNotContain(token);
            assertThat(acceptBody).as("token %s", token).doesNotContain(token);
            assertThat(JSON.readTree(previewBody).get("instance").asString()).isEqualTo("/api/v1/invitations/REDACTED");
            assertThat(JSON.readTree(acceptBody).get("instance").asString())
                .isEqualTo("/api/v1/invitations/REDACTED/accept");
        }
        assertThat(users(KAMAL)).isZero();
    }

    @Test
    void suspendedTenantIs403_BR031() throws Exception {
        Issued issued = issuedCashier(KAMAL);
        Issued existing = issued(Persona.OWNER_A, invite(Persona.OWNER_B.email, "CASHIER", branchA1));
        String ownerB = token(Persona.OWNER_B);
        setTenantStatus(tenantA, "SUSPENDED");

        preview(issued.token()).andExpect(problem(403, TENANT_SUSPENDED));
        acceptAnonymously(issued.token(), newAccount()).andExpect(problem(403, TENANT_SUSPENDED));
        acceptWithToken(existing.token(), ownerB).andExpect(problem(403, TENANT_SUSPENDED));

        assertThat(storedStatus(issued.id())).isEqualTo("PENDING");
        assertThat(storedStatus(existing.id())).isEqualTo("PENDING");
        assertThat(users(KAMAL)).isZero();
    }

    // ------------------------------------------------------ accept, new account

    @Test
    void newAccountJoinsTheTenant_FR074() throws Exception {
        Issued issued = issued(Persona.OWNER_A, invite(KAMAL, "CASHIER", branchA1, branchA2));
        Instant acceptedAt = clock.instant();

        String body = acceptAnonymously(issued.token(), newAccount()).andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();

        JsonNode json = JSON.readTree(body);
        assertThat(json.propertyNames()).containsExactlyInAnyOrder("tenantId", "tenantSlug");
        assertThat(json.get("tenantId").asString()).isEqualTo(tenantA.toString());
        assertThat(json.get("tenantSlug").asString()).isEqualTo("perera-foods");
        assertThat(body).doesNotContain(issued.token()).doesNotContain(NEW_PASSWORD).doesNotContain("accessToken");

        Map<String, Object> user = jdbc.queryForMap(
            "select id, full_name, phone, status, password_hash from users where email = ?", KAMAL);
        assertThat(user).containsEntry("full_name", "Kamal Silva").containsEntry("phone", "+94771234567")
            .containsEntry("status", "ACTIVE");
        String hash = (String) user.get("password_hash");
        assertThat(hash).startsWith("$2").contains("$12$").isNotEqualTo(NEW_PASSWORD);   // NFR-001, NFR-002
        assertThat(passwordMatches(NEW_PASSWORD, hash)).isTrue();

        UUID userId = (UUID) user.get("id");
        Map<String, Object> membership = membershipRow(userId, tenantA);
        assertThat(membership).containsEntry("role", "CASHIER").containsEntry("all_branches", false)
            .containsEntry("status", "ACTIVE");
        assertThat(branchIdsOf((UUID) membership.get("id"))).containsExactlyInAnyOrder(branchA1, branchA2);

        Map<String, Object> invitation = jdbc.queryForMap(
            "select status, accepted_at from user_invitations where id = ?", issued.id());
        assertThat(invitation.get("status")).isEqualTo("ACCEPTED");
        assertThat(((Timestamp) invitation.get("accepted_at")).toInstant()).isEqualTo(acceptedAt);

        // Accepting does not log in; the person logs in with the new password and sees the tenant.
        String accessToken = login(KAMAL, NEW_PASSWORD);
        me(accessToken).andExpect(status().isOk())
            .andExpect(jsonPath("$.memberships[0].tenantId").value(tenantA.toString()))
            .andExpect(jsonPath("$.memberships[0].role").value("CASHIER"));
    }

    @Test
    void acceptIsAudited_FR068() throws Exception {
        Issued issued = issuedCashier(KAMAL);
        acceptAnonymously(issued.token(), newAccount()).andExpect(status().isCreated());
        UUID userId = userIdOf(KAMAL);
        UUID membershipId = (UUID) membershipRow(userId, tenantA).get("id");

        assertThat(auditRow(ACCEPTED)).containsEntry("tenant_id", tenantA).containsEntry("actor_user_id", userId)
            .containsEntry("entity_type", "INVITATION").containsEntry("entity_id", issued.id());
        assertThat(auditRow(MEMBERSHIP_CREATED)).containsEntry("tenant_id", tenantA)
            .containsEntry("actor_user_id", userId)
            .containsEntry("entity_type", "MEMBERSHIP").containsEntry("entity_id", membershipId);
        JsonNode details = auditDetails(MEMBERSHIP_CREATED);
        assertThat(details.get("role").asString()).isEqualTo("CASHIER");
        assertThat(details.get("email").asString()).isEqualTo(KAMAL);
        assertThat(details.get("invitationId").asString()).isEqualTo(issued.id().toString());
        for (String action : List.of(ACCEPTED, MEMBERSHIP_CREATED)) {
            assertThat(auditDetails(action).toString()).doesNotContain(issued.token())
                .doesNotContain(InvitationIssueTest.sha256Hex(issued.token())).doesNotContain(NEW_PASSWORD);
        }
    }

    @Test
    void ownerInvitationCreatesAnAllBranchesMembership_BR004() throws Exception {
        Issued issued = issued(Persona.OWNER_A, inviteAllBranches(KAMAL, "OWNER"));
        acceptAnonymously(issued.token(), newAccount()).andExpect(status().isCreated());

        Map<String, Object> membership = membershipRow(userIdOf(KAMAL), tenantA);
        assertThat(membership).containsEntry("role", "OWNER").containsEntry("all_branches", true);
        assertThat(branchIdsOf((UUID) membership.get("id"))).isEmpty();
    }

    @Test
    void invalidNewAccountBodyIs400AndTheInvitationStaysUsable() throws Exception {
        Issued issued = issuedCashier(KAMAL);

        acceptAnonymously(issued.token(), body("fullName", "Kamal Silva", "password", "short-7"))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.password").value("must be at least 8 characters"));
        acceptAnonymously(issued.token(), body("fullName", "Kamal", "password", "é".repeat(37)))
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.password").exists());
        acceptAnonymously(issued.token(), body("fullName", " ", "password", NEW_PASSWORD, "phone", "1".repeat(31)))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.fullName").exists())
            .andExpect(jsonPath("$.errors.phone").exists());
        acceptAnonymously(issued.token(), body("fullName", "Kamal", "password", NEW_PASSWORD, "email", "x@example.lk"))
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.email").exists());
        acceptAnonymously(issued.token(), null).andExpect(problem(400, "MALFORMED_REQUEST"));

        assertThat(storedStatus(issued.id())).isEqualTo("PENDING");
        assertThat(users(KAMAL)).isZero();
        acceptAnonymously(issued.token(), newAccount()).andExpect(status().isCreated());
    }

    @Test
    void anonymousAcceptForAnEmailWithAnAccountIs409() throws Exception {
        Issued issued = issued(Persona.OWNER_A, invite(Persona.OWNER_B.email, "CASHIER", branchA1));

        acceptAnonymously(issued.token(), newAccount()).andExpect(problem(409, "ACCOUNT_EXISTS_LOGIN_REQUIRED"));
        // Also without a body: the client learns to send the person to log in.
        acceptAnonymously(issued.token(), null).andExpect(problem(409, "ACCOUNT_EXISTS_LOGIN_REQUIRED"));

        assertThat(storedStatus(issued.id())).isEqualTo("PENDING");
        assertThat(count("select count(*) from tenant_memberships where user_id = ?", userId(Persona.OWNER_B)))
            .isEqualTo(1);
        assertThat(passwordMatches(PASSWORD, storedPasswordHash(userId(Persona.OWNER_B)))).isTrue();
    }

    // ------------------------------------------------- accept, existing account

    @Test
    void loggedInUserWithTheInvitedEmailJoins_BR003() throws Exception {
        Issued issued = issued(Persona.OWNER_A, invite(Persona.OWNER_B.email, "KITCHEN_STAFF", branchA2));

        // The body is ignored when a token is sent, even an invalid one.
        mvc.perform(post(ACCEPT, issued.token())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(Persona.OWNER_B))
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body("fullName", "", "password", "x"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tenantId").value(tenantA.toString()));

        Map<String, Object> joined = membershipRow(userId(Persona.OWNER_B), tenantA);
        assertThat(joined).containsEntry("role", "KITCHEN_STAFF").containsEntry("all_branches", false)
            .containsEntry("status", "ACTIVE");
        assertThat(branchIdsOf((UUID) joined.get("id"))).containsExactly(branchA2);
        // Their own tenant is untouched.
        assertThat(membershipRow(userId(Persona.OWNER_B), tenantB)).containsEntry("role", "OWNER")
            .containsEntry("all_branches", true).containsEntry("status", "ACTIVE");
        assertThat(storedStatus(issued.id())).isEqualTo("ACCEPTED");
        assertThat(auditRow(ACCEPTED)).containsEntry("actor_user_id", userId(Persona.OWNER_B));
        assertThat(auditCount(MEMBERSHIP_CREATED)).isEqualTo(1);
        assertThat(users(Persona.OWNER_B.email)).isEqualTo(1);
    }

    @Test
    void anotherLoggedInUserIs403_FR074() throws Exception {
        Issued issued = issuedCashier(KAMAL);
        int membershipsBefore = count("select count(*) from tenant_memberships where tenant_id = ?", tenantA);

        acceptWithToken(issued.token(), token(Persona.OWNER_B)).andExpect(problem(403, "INVITATION_EMAIL_MISMATCH"));
        acceptWithToken(issued.token(), token(Persona.NO_MEMBERSHIP)).andExpect(problem(403, "INVITATION_EMAIL_MISMATCH"));

        assertThat(storedStatus(issued.id())).isEqualTo("PENDING");
        assertThat(count("select count(*) from tenant_memberships where tenant_id = ?", tenantA))
            .isEqualTo(membershipsBefore);
    }

    @Test
    void inactiveUserIs403() throws Exception {
        createUser(KAMAL);
        String kamal = login(KAMAL).accessToken();
        Issued issued = issuedCashier(KAMAL);
        setUserStatus(userIdOf(KAMAL), "INACTIVE");

        acceptWithToken(issued.token(), kamal).andExpect(problem(403, "ACCOUNT_INACTIVE"));
        assertThat(storedStatus(issued.id())).isEqualTo("PENDING");
        assertThat(count("select count(*) from tenant_memberships where user_id = ?", userIdOf(KAMAL))).isZero();
    }

    @Test
    void inactiveMembershipIsReactivatedWithTheInvitedRoleAndBranches_D9() throws Exception {
        Member former = createMember(KAMAL, tenantA, "MANAGER", false, "INACTIVE", branchA1);
        Issued issued = issued(Persona.OWNER_A, invite(KAMAL, "CASHIER", branchA2));

        acceptWithToken(issued.token(), login(KAMAL).accessToken()).andExpect(status().isCreated());

        Map<String, Object> membership = membershipRow(former.userId(), tenantA);
        assertThat(membership).containsEntry("id", former.membershipId()).containsEntry("role", "CASHIER")
            .containsEntry("all_branches", false).containsEntry("status", "ACTIVE");
        assertThat(branchIdsOf(former.membershipId())).containsExactly(branchA2);
        assertThat(count("select count(*) from tenant_memberships where user_id = ?", former.userId())).isEqualTo(1);
        assertThat(auditCount(MEMBERSHIP_REACTIVATED)).isEqualTo(1);
        assertThat(auditCount(MEMBERSHIP_CREATED)).isZero();
        assertThat(auditRow(MEMBERSHIP_REACTIVATED)).containsEntry("entity_id", former.membershipId());
    }

    @Test
    void reactivationCanGrantAllBranches_D9() throws Exception {
        String inactive = token(Persona.INACTIVE_MEMBER_A);
        Issued issued = issued(Persona.OWNER_A, invite(Persona.INACTIVE_MEMBER_A.email, "KITCHEN_STAFF", branchA1));

        acceptWithToken(issued.token(), inactive).andExpect(status().isCreated());

        UUID membershipId = membershipId(Persona.INACTIVE_MEMBER_A);
        assertThat(membershipRow(userId(Persona.INACTIVE_MEMBER_A), tenantA)).containsEntry("id", membershipId)
            .containsEntry("role", "KITCHEN_STAFF").containsEntry("all_branches", false)
            .containsEntry("status", "ACTIVE");
        assertThat(branchIdsOf(membershipId)).containsExactly(branchA1);
    }

    @Test
    void alreadyActiveMemberIs409AndTheInvitationStaysPending() throws Exception {
        UUID kamal = createUser(KAMAL);
        Issued issued = issuedCashier(KAMAL);
        insertMembership(kamal, tenantA, "KITCHEN_STAFF", false, "ACTIVE", branchA2);

        acceptWithToken(issued.token(), login(KAMAL).accessToken()).andExpect(problem(409, "ALREADY_A_MEMBER"));

        assertThat(storedStatus(issued.id())).isEqualTo("PENDING");
        assertThat(membershipRow(kamal, tenantA)).containsEntry("role", "KITCHEN_STAFF");
    }

    // ----------------------------------------------------- BR-036 required tests

    @Test
    void acceptAnExpiredInvitation_BR036() throws Exception {
        Issued issued = issuedCashier(KAMAL);
        expire(issued.id());

        acceptAnonymously(issued.token(), newAccount()).andExpect(problem(410, "INVITATION_EXPIRED"));

        // The status update committed even though the request failed.
        assertThat(storedStatus(issued.id())).isEqualTo("EXPIRED");
        assertThat(users(KAMAL)).isZero();
        assertThat(auditCount(ACCEPTED)).isZero();
        acceptAnonymously(issued.token(), newAccount()).andExpect(problem(410, "INVITATION_NOT_ACTIVE"));
    }

    @Test
    void acceptARevokedInvitation_BR036() throws Exception {
        Issued issued = issuedCashier(KAMAL);
        perform(Persona.OWNER_A, post(REVOKE, tenantA, issued.id())).andExpect(status().isNoContent());

        acceptAnonymously(issued.token(), newAccount()).andExpect(problem(410, "INVITATION_NOT_ACTIVE"));
        assertThat(users(KAMAL)).isZero();
    }

    @Test
    void acceptAnAlreadyAcceptedInvitation_BR036() throws Exception {
        Issued issued = issuedCashier(KAMAL);
        acceptAnonymously(issued.token(), newAccount()).andExpect(status().isCreated());

        acceptAnonymously(issued.token(), newAccount()).andExpect(problem(410, "INVITATION_NOT_ACTIVE"));
        acceptWithToken(issued.token(), login(KAMAL, NEW_PASSWORD)).andExpect(problem(410, "INVITATION_NOT_ACTIVE"));
        assertThat(count("select count(*) from tenant_memberships where user_id = ?", userIdOf(KAMAL))).isEqualTo(1);
    }

    @Test
    void branchDeactivatedBetweenIssueAndAccept_BR036() throws Exception {
        Issued issued = issued(Persona.OWNER_A, invite(KAMAL, "CASHIER", branchA1, branchA2));
        Issued existing = issued(Persona.OWNER_A, invite(Persona.OWNER_B.email, "CASHIER", branchA2));
        setBranchStatus(branchA2, "INACTIVE");

        acceptAnonymously(issued.token(), newAccount()).andExpect(problem(422, "BRANCH_NO_LONGER_ACTIVE"));
        acceptWithToken(existing.token(), token(Persona.OWNER_B)).andExpect(problem(422, "BRANCH_NO_LONGER_ACTIVE"));

        assertThat(storedStatus(issued.id())).isEqualTo("PENDING");
        assertThat(storedStatus(existing.id())).isEqualTo("PENDING");
        assertThat(users(KAMAL)).isZero();
        assertThat(count("select count(*) from tenant_memberships where user_id = ?", userId(Persona.OWNER_B)))
            .isEqualTo(1);

        setBranchStatus(branchA2, "ACTIVE");
        acceptAnonymously(issued.token(), newAccount()).andExpect(status().isCreated());
    }

    @Test
    void acceptTwiceConcurrentlyCreatesOneMembership_BR036() throws Exception {
        Issued issued = issuedCashier(KAMAL);

        List<MockHttpServletResponse> responses = concurrently(
            () -> acceptAnonymously(issued.token(), newAccount()).andReturn().getResponse(),
            () -> acceptAnonymously(issued.token(), newAccount()).andReturn().getResponse());

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(201, 410);
        assertThat(users(KAMAL)).isEqualTo(1);
        assertThat(count("select count(*) from tenant_memberships where user_id = ?", userIdOf(KAMAL))).isEqualTo(1);
        assertThat(storedStatus(issued.id())).isEqualTo("ACCEPTED");
        assertThat(auditCount(ACCEPTED)).isEqualTo(1);
    }

    @Test
    void acceptTwiceConcurrentlyWithAnExistingAccount_BR036() throws Exception {
        Issued issued = issued(Persona.OWNER_A, invite(Persona.OWNER_B.email, "CASHIER", branchA1));
        String ownerB = token(Persona.OWNER_B);

        List<MockHttpServletResponse> responses = concurrently(
            () -> acceptWithToken(issued.token(), ownerB).andReturn().getResponse(),
            () -> acceptWithToken(issued.token(), ownerB).andReturn().getResponse());

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(201, 410);
        assertThat(count("select count(*) from tenant_memberships where user_id = ? and tenant_id = ?",
            userId(Persona.OWNER_B), tenantA)).isEqualTo(1);
    }

    // ---------------------------------------------------------------- helpers

    private String login(String email, String password) throws Exception {
        return session(loginRequest(email, password).andExpect(status().isOk()).andReturn()).accessToken();
    }

    @Test
    void previewIgnoresAnyAuthorizationHeader() throws Exception {
        Issued issued = issuedCashier(KAMAL);
        mvc.perform(get(PREVIEW, issued.token()).header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
            .andExpect(status().isOk());
    }
}
