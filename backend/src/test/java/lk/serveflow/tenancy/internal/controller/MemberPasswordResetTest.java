package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;

/**
 * {@code POST /api/v1/tenants/{tenantId}/members/{membershipId}/password-reset} (FR-075, FR-019,
 * NFR-001, NFR-002, NFR-008, decision D4, issue #32). Tenant isolation is in {@link MemberIsolationTest}.
 */
@ExtendWith(OutputCaptureExtension.class)
class MemberPasswordResetTest extends MemberTestSupport {

    private static final String NEW_PASSWORD = "kamal-new-password-1";

    /** Issues as {@code persona} for {@code membershipId} in tenant A and expects 201. */
    private Link issued(Persona persona, UUID membershipId) throws Exception {
        MockHttpServletResponse response = reset(persona, membershipId).andExpect(status().isCreated())
            .andReturn().getResponse();
        return new Link(JSON.readTree(response.getContentAsString()), response);
    }

    private record Link(JsonNode json, MockHttpServletResponse response) {
        String url() {
            return json.get("resetUrl").asString();
        }

        String token() {
            return tokenOf(url());
        }
    }

    @Test
    void managerIssuesALinkThatResetsTheCashiersPassword_FR075(CapturedOutput output) throws Exception {
        Instant now = clock.instant();
        UUID cashier = userId(Persona.CASHIER_A1);

        Link link = issued(Persona.MANAGER_A1, membershipId(Persona.CASHIER_A1));

        assertThat(link.json().propertyNames()).containsExactlyInAnyOrder("resetUrl", "expiresAt");
        assertThat(link.url()).startsWith(RESET_URL_PREFIX);
        assertThat(link.token()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(Instant.parse(link.json().get("expiresAt").asString())).isEqualTo(now.plus(Duration.ofHours(24)));
        assertThat(link.response().getHeader(HttpHeaders.CACHE_CONTROL)).contains("no-store");

        Map<String, Object> row = jdbc.queryForMap(
            "select token_hash, created_by, used_at, revoked_at from password_reset_tokens where user_id = ?", cashier);
        assertThat(row.get("token_hash")).isEqualTo(sha256Hex(link.token()));
        assertThat(row.get("created_by")).isEqualTo(userId(Persona.MANAGER_A1));
        assertThat(row.get("used_at")).isNull();

        // One audit entry, written by the identity module, in this tenant, naming the actor.
        assertThat(auditCount(RESET_ISSUED)).isEqualTo(1);
        assertThat(auditRow(RESET_ISSUED)).containsEntry("tenant_id", tenantA)
            .containsEntry("actor_user_id", userId(Persona.MANAGER_A1))
            .containsEntry("entity_id", cashier);
        assertThat(membershipAuditCount()).isZero();

        // The link works through the public reset endpoint, and the member can log in with the new password.
        resetPassword(link.token(), NEW_PASSWORD).andExpect(status().isNoContent());
        loginRequest(Persona.CASHIER_A1.email, NEW_PASSWORD).andExpect(status().isOk());
        loginRequest(Persona.CASHIER_A1.email, PASSWORD).andExpect(problem(401, "INVALID_CREDENTIALS"));

        // The link is only in the 201 response: not in the audit, the database or the logs.
        List<String> secrets = List.of(link.token(), link.url(), sha256Hex(link.token()), NEW_PASSWORD);
        String audits = String.join("\n", jdbc.queryForList(
            "select action || ' ' || coalesce(entity_type, '') || ' ' || details::text from audit_logs", String.class));
        for (String secret : secrets) {
            assertThat(audits).doesNotContain(secret);
            assertThat(output.getAll()).doesNotContain(secret);
        }
        assertThat(audits).doesNotContain("/reset-password/");
    }

    @Test
    void ownerMayIssueForAnotherOwnerButNotForThemselves() throws Exception {
        Member secondOwner = createMember("owner.two@example.lk", tenantA, "OWNER", true, "ACTIVE");

        issued(Persona.OWNER_A, secondOwner.membershipId());

        reset(Persona.OWNER_A, membershipId(Persona.OWNER_A)).andExpect(problem(403, CANNOT_MODIFY_SELF));
        reset(Persona.MANAGER_A1, membershipId(Persona.MANAGER_A1)).andExpect(problem(403, CANNOT_MODIFY_SELF));
        assertThat(resetTokens(userId(Persona.OWNER_A))).isZero();
        assertThat(resetTokens(userId(Persona.MANAGER_A1))).isZero();
    }

    @Test
    void managerCannotIssueOutsideTheirScope_SRS25() throws Exception {
        Member otherManager = createMember("manager.two@example.lk", tenantA, "MANAGER", false, "ACTIVE", branchA1);
        for (UUID target : List.of(membershipId(Persona.CASHIER_A2), membershipId(Persona.OWNER_A),
                otherManager.membershipId())) {
            reset(Persona.MANAGER_A1, target).andExpect(problem(403, MEMBER_OUT_OF_SCOPE));
        }
        assertThat(count("select count(*) from password_reset_tokens")).isZero();
        assertThat(auditCount(RESET_ISSUED)).isZero();
    }

    @Test
    void aUserInAnotherTenantGetsNoLink_FR019() throws Exception {
        UUID user = userId(Persona.TWO_TENANT_CASHIER);

        reset(Persona.OWNER_A, membershipId(Persona.TWO_TENANT_CASHIER))
            .andExpect(problem(409, "USER_IN_MULTIPLE_TENANTS"));
        reset(Persona.MANAGER_A1, membershipId(Persona.TWO_TENANT_CASHIER))
            .andExpect(problem(409, "USER_IN_MULTIPLE_TENANTS"));
        // Any status of the other membership counts.
        jdbc.update("update tenant_memberships set status = 'INACTIVE' where id = ?", twoTenantCashierMembershipB);
        reset(Persona.OWNER_A, membershipId(Persona.TWO_TENANT_CASHIER))
            .andExpect(problem(409, "USER_IN_MULTIPLE_TENANTS"));

        assertThat(resetTokens(user)).isZero();
        assertThat(auditCount(RESET_ISSUED)).isZero();
    }

    @Test
    void anInactiveMembershipOrUserGetsNoLink() throws Exception {
        UUID cashier = membershipId(Persona.CASHIER_A2);
        updated(Persona.OWNER_A, cashier, body("status", "INACTIVE"));
        reset(Persona.OWNER_A, cashier).andExpect(problem(409, "MEMBER_NOT_ACTIVE"));

        updated(Persona.OWNER_A, cashier, body("status", "ACTIVE"));
        setUserStatus(userId(Persona.CASHIER_A2), "INACTIVE");
        reset(Persona.OWNER_A, cashier).andExpect(problem(409, "MEMBER_NOT_ACTIVE"));

        assertThat(resetTokens(userId(Persona.CASHIER_A2))).isZero();
        assertThat(auditCount(RESET_ISSUED)).isZero();
    }

    @Test
    void issuingAgainRevokesTheEarlierLink_FR075() throws Exception {
        Link first = issued(Persona.OWNER_A, membershipId(Persona.CASHIER_A1));
        Link second = issued(Persona.OWNER_A, membershipId(Persona.CASHIER_A1));

        assertThat(second.token()).isNotEqualTo(first.token());
        resetPassword(first.token(), NEW_PASSWORD).andExpect(problem(410, "RESET_LINK_INVALID"));
        resetPassword(second.token(), NEW_PASSWORD).andExpect(status().isNoContent());
        assertThat(auditCount(RESET_ISSUED)).isEqualTo(2);
    }

    static String sha256Hex(String value) throws Exception {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII)));
    }
}
