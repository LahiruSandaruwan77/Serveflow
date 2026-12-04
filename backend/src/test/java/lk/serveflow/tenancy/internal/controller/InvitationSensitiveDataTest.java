package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * No response other than issue and resend, no audit row and no log line contains an invitation token,
 * its link or its hash, or a password (NFR-008, FR-068, decision D8, issue #31). Runs every invitation
 * flow, including the failure paths.
 */
@ExtendWith(OutputCaptureExtension.class)
class InvitationSensitiveDataTest extends InvitationTestSupport {

    @Test
    void invitationSecretsNeverLeak_NFR008(CapturedOutput output) throws Exception {
        List<Issued> issued = new ArrayList<>();
        List<MockHttpServletResponse> responses = new ArrayList<>();

        Issued accepted = issuedCashier(KAMAL);
        Issued expired = issuedCashier("expired@example.lk");
        // In A2, so MANAGER_A1's resend below is refused (out of scope) and the link keeps working.
        Issued existing = issued(Persona.OWNER_A, invite(Persona.OWNER_B.email, "CASHIER", branchA2));
        Issued revoked = issuedCashier("revoked@example.lk");
        Issued resentOld = issuedCashier("resent@example.lk");
        String resendBody = perform(Persona.OWNER_A, post(RESEND, tenantA, resentOld.id()))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Issued resentNew = Issued.of(JSON.readTree(resendBody));
        issued.addAll(List.of(accepted, expired, existing, revoked, resentOld, resentNew));
        expire(expired.id());

        responses.add(perform(Persona.OWNER_A, post(REVOKE, tenantA, revoked.id())).andReturn().getResponse());
        responses.add(perform(Persona.OWNER_A, get(INVITATIONS, tenantA)).andReturn().getResponse());
        responses.add(issue(Persona.OWNER_A, invite(KAMAL, "CASHIER", branchA1)).andReturn().getResponse());
        responses.add(perform(Persona.MANAGER_A1, post(RESEND, tenantA, existing.id())).andReturn().getResponse());

        for (Issued each : issued) {
            responses.add(preview(each.token()).andReturn().getResponse());
        }
        responses.add(acceptAnonymously(accepted.token(), body("fullName", "Kamal", "password", "short-7"))
            .andReturn().getResponse());
        responses.add(acceptAnonymously(accepted.token(), newAccount()).andExpect(status().isCreated())
            .andReturn().getResponse());
        responses.add(acceptAnonymously(accepted.token(), newAccount()).andReturn().getResponse());
        responses.add(acceptAnonymously(expired.token(), newAccount()).andReturn().getResponse());
        responses.add(acceptAnonymously(revoked.token(), newAccount()).andReturn().getResponse());
        responses.add(acceptAnonymously(existing.token(), newAccount()).andReturn().getResponse());
        responses.add(acceptWithToken(existing.token(), token(Persona.NO_MEMBERSHIP)).andReturn().getResponse());
        responses.add(mvc.perform(post(ACCEPT, existing.token()).header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
            .andReturn().getResponse());
        responses.add(acceptWithToken(existing.token(), token(Persona.OWNER_B)).andExpect(status().isCreated())
            .andReturn().getResponse());
        responses.add(acceptWithToken(resentOld.token(), token(Persona.OWNER_B)).andReturn().getResponse());

        List<String> secrets = new ArrayList<>(List.of(NEW_PASSWORD, "short-7", passwordHash()));
        for (Issued each : issued) {
            secrets.add(each.token());
            secrets.add(each.inviteUrl());
            secrets.add(InvitationIssueTest.sha256Hex(each.token()));
        }
        secrets.addAll(jdbc.queryForList("select token_hash from user_invitations", String.class));
        secrets.add(jdbc.queryForObject("select password_hash from users where email = ?", String.class, KAMAL));
        assertThat(secrets).hasSizeGreaterThanOrEqualTo(3 + 6 * 3 + 6);

        for (MockHttpServletResponse response : responses) {
            String body = response.getContentAsString();
            for (String secret : secrets) {
                assertThat(body).doesNotContain(secret);
            }
            for (String name : response.getHeaderNames()) {
                for (String value : response.getHeaders(name)) {
                    for (String secret : secrets) {
                        assertThat(value).as("header %s", name).doesNotContain(secret);
                    }
                }
            }
        }

        List<String> auditRows = jdbc.queryForList(
            "select action || ' ' || coalesce(entity_type, '') || ' ' || details::text from audit_logs", String.class);
        assertThat(auditRows).anyMatch(r -> r.startsWith(ISSUED)).anyMatch(r -> r.startsWith(RESENT))
            .anyMatch(r -> r.startsWith(REVOKED)).anyMatch(r -> r.startsWith(ACCEPTED))
            .anyMatch(r -> r.startsWith(MEMBERSHIP_CREATED));
        for (String row : auditRows) {
            for (String secret : secrets) {
                assertThat(row).doesNotContain(secret);
            }
            assertThat(row).doesNotContain("/invitations/");
        }

        // The default notifier logs who was invited (D8), never the link.
        assertThat(output.getAll()).contains("Invitation " + accepted.id() + " issued to " + KAMAL + " as CASHIER");
        for (String secret : secrets) {
            assertThat(output.getAll()).doesNotContain(secret);
        }
    }
}
