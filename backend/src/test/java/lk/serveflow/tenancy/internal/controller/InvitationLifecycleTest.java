package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

/**
 * Listing, resending and revoking invitations (FR-074, BR-036, SRS 2.5, SRS 5.2 paging, issue #31).
 */
class InvitationLifecycleTest extends InvitationTestSupport {

    private JsonNode list(Object persona, MockHttpServletRequestBuilder request) throws Exception {
        String body = (persona instanceof Persona p ? perform(p, request) : mvc.perform(request
                .header("Authorization", "Bearer " + persona)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JSON.readTree(body);
    }

    private static List<String> emails(JsonNode page) {
        List<String> emails = new ArrayList<>();
        page.get("items").forEach(item -> emails.add(item.get("email").asString()));
        return emails;
    }

    private void markAccepted(UUID invitationId) {
        jdbc.update("update user_invitations set status = 'ACCEPTED', accepted_at = now() where id = ?", invitationId);
    }

    // ------------------------------------------------------------------ list

    @Test
    void listShowsEffectiveStatusAndNeverTheLink_BR036() throws Exception {
        Issued pending = issuedCashier("pending@example.lk");
        Issued expired = issuedCashier("expired@example.lk");
        expire(expired.id());
        Issued revoked = issuedCashier("revoked@example.lk");
        perform(Persona.OWNER_A, post(REVOKE, tenantA, revoked.id())).andExpect(status().isNoContent());
        Issued accepted = issuedCashier("accepted@example.lk");
        markAccepted(accepted.id());

        String raw = perform(Persona.OWNER_A, get(INVITATIONS, tenantA)).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        JsonNode page = JSON.readTree(raw);

        assertThat(page.get("totalElements").asLong()).isEqualTo(4);
        assertThat(page.propertyNames()).containsExactlyInAnyOrder("items", "page", "size", "totalElements", "totalPages");
        for (JsonNode item : page.get("items")) {
            assertThat(item.propertyNames()).containsExactlyInAnyOrder("id", "email", "role", "allBranches", "branchIds",
                "status", "expiresAt", "createdAt", "invitedBy", "acceptedAt");
            assertThat(item.get("invitedBy").asString()).isEqualTo(userId(Persona.OWNER_A).toString());
        }
        for (Issued issued : List.of(pending, expired, revoked, accepted)) {
            assertThat(raw).doesNotContain(issued.token()).doesNotContain(InvitationIssueTest.sha256Hex(issued.token()));
        }
        assertThat(raw).doesNotContain("inviteUrl").doesNotContain("token");

        assertThat(statusOf(page, expired.id())).isEqualTo("EXPIRED");
        assertThat(statusOf(page, pending.id())).isEqualTo("PENDING");
        assertThat(statusOf(page, revoked.id())).isEqualTo("REVOKED");
        assertThat(statusOf(page, accepted.id())).isEqualTo("ACCEPTED");
        assertThat(storedStatus(expired.id())).isEqualTo("PENDING");   // listing writes nothing

        assertThat(emails(list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("status", "PENDING"))))
            .containsExactly("pending@example.lk");
        assertThat(emails(list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("status", "expired"))))
            .containsExactly("expired@example.lk");
        assertThat(emails(list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("status", "REVOKED"))))
            .containsExactly("revoked@example.lk");
        assertThat(emails(list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("status", "ACCEPTED"))))
            .containsExactly("accepted@example.lk");
    }

    private static String statusOf(JsonNode page, UUID id) {
        for (JsonNode item : page.get("items")) {
            if (item.get("id").asString().equals(id.toString())) {
                return item.get("status").asString();
            }
        }
        throw new AssertionError("Not listed: " + id);
    }

    @Test
    void listIsTenantScoped_BR001() throws Exception {
        issuedCashier(KAMAL);
        assertThat(list(Persona.OWNER_B, get(INVITATIONS, tenantB)).get("totalElements").asLong()).isZero();
    }

    @Test
    void managerSeesOnlyInvitationsTheyCouldHaveIssued_SRS25() throws Exception {
        issued(Persona.OWNER_A, invite("cashier-a1@example.lk", "CASHIER", branchA1));
        issued(Persona.OWNER_A, invite("cook-a1@example.lk", "KITCHEN_STAFF", branchA1));
        issued(Persona.OWNER_A, invite("cashier-a2@example.lk", "CASHIER", branchA2));
        issued(Persona.OWNER_A, invite("cashier-both@example.lk", "CASHIER", branchA1, branchA2));
        issued(Persona.OWNER_A, inviteAllBranches("cashier-all@example.lk", "CASHIER"));
        issued(Persona.OWNER_A, invite("manager-a1@example.lk", "MANAGER", branchA1));
        issued(Persona.OWNER_A, inviteAllBranches("owner@example.lk", "OWNER"));

        assertThat(emails(list(Persona.MANAGER_A1, get(INVITATIONS, tenantA).param("sort", "email"))))
            .containsExactly("cashier-a1@example.lk", "cook-a1@example.lk");

        Member allBranches = createMember("manager.all@example.lk", tenantA, "MANAGER", true, "ACTIVE");
        assertThat(emails(list(login(allBranches.email()).accessToken(), get(INVITATIONS, tenantA).param("sort", "email"))))
            .containsExactly("cashier-a1@example.lk", "cashier-a2@example.lk", "cashier-all@example.lk",
                "cashier-both@example.lk", "cook-a1@example.lk");

        assertThat(list(Persona.OWNER_A, get(INVITATIONS, tenantA)).get("totalElements").asLong()).isEqualTo(7);
    }

    @Test
    void listIsPagedAndSorted_SRS52() throws Exception {
        issuedCashier("b@example.lk");
        clock.advance(Duration.ofSeconds(1));
        issuedCashier("c@example.lk");
        clock.advance(Duration.ofSeconds(1));
        issuedCashier("a@example.lk");

        JsonNode first = list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("size", "2"));
        assertThat(emails(first)).containsExactly("a@example.lk", "c@example.lk");   // newest first by default
        assertThat(first.get("page").asInt()).isZero();
        assertThat(first.get("size").asInt()).isEqualTo(2);
        assertThat(first.get("totalElements").asLong()).isEqualTo(3);
        assertThat(first.get("totalPages").asInt()).isEqualTo(2);
        JsonNode second = list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("size", "2").param("page", "1"));
        assertThat(emails(second)).containsExactly("b@example.lk");
        assertThat(emails(list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("page", "5")))).isEmpty();

        assertThat(emails(list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("sort", "email,asc"))))
            .containsExactly("a@example.lk", "b@example.lk", "c@example.lk");
        assertThat(emails(list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("sort", "email,DESC"))))
            .containsExactly("c@example.lk", "b@example.lk", "a@example.lk");
        assertThat(emails(list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("sort", "expiresAt"))))
            .containsExactly("b@example.lk", "c@example.lk", "a@example.lk");
        assertThat(emails(list(Persona.OWNER_A, get(INVITATIONS, tenantA).param("sort", "createdAt,asc"))))
            .containsExactly("b@example.lk", "c@example.lk", "a@example.lk");
    }

    @Test
    void invalidPagingSortOrStatusIs400() throws Exception {
        perform(Persona.OWNER_A, get(INVITATIONS, tenantA).param("page", "-1").param("size", "101")
                .param("sort", "tokenHash").param("status", "OPEN"))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.page").exists())
            .andExpect(jsonPath("$.errors.size").exists())
            .andExpect(jsonPath("$.errors.sort").exists())
            .andExpect(jsonPath("$.errors.status").exists());
        for (String sort : List.of("email,up", "email,asc,id", "created_at", "id", ",asc")) {
            perform(Persona.OWNER_A, get(INVITATIONS, tenantA).param("sort", sort))
                .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.sort").exists());
        }
        for (String size : List.of("0", "abc", "1.5")) {
            perform(Persona.OWNER_A, get(INVITATIONS, tenantA).param("size", size))
                .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.size").exists());
        }
        perform(Persona.OWNER_A, get(INVITATIONS, tenantA).param("status", "ALL"))
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.status").exists());
    }

    // ---------------------------------------------------------------- resend

    @Test
    void resendInvalidatesTheOldToken_BR036() throws Exception {
        Issued old = issued(Persona.OWNER_A, invite(KAMAL, "KITCHEN_STAFF", branchA1, branchA2));

        String body = perform(Persona.OWNER_A, post(RESEND, tenantA, old.id())).andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        Issued fresh = Issued.of(JSON.readTree(body));

        assertThat(fresh.id()).isNotEqualTo(old.id());
        assertThat(fresh.token()).isNotEqualTo(old.token());
        assertThat(fresh.json().get("email").asString()).isEqualTo(KAMAL);
        assertThat(fresh.json().get("role").asString()).isEqualTo("KITCHEN_STAFF");
        assertThat(fresh.json().get("status").asString()).isEqualTo("PENDING");
        assertThat(fresh.json().get("branchIds").values()).extracting(JsonNode::asString)
            .containsExactlyInAnyOrder(branchA1.toString(), branchA2.toString());
        assertThat(storedStatus(old.id())).isEqualTo("REVOKED");
        assertThat(storedStatus(fresh.id())).isEqualTo("PENDING");

        preview(old.token()).andExpect(problem(410, "INVITATION_NOT_ACTIVE"));
        acceptAnonymously(old.token(), newAccount()).andExpect(problem(410, "INVITATION_NOT_ACTIVE"));
        preview(fresh.token()).andExpect(status().isOk());

        assertThat(auditRow(RESENT)).containsEntry("actor_user_id", userId(Persona.OWNER_A))
            .containsEntry("entity_type", "INVITATION").containsEntry("entity_id", fresh.id())
            .containsEntry("tenant_id", tenantA);
        JsonNode details = auditDetails(RESENT);
        assertThat(details.get("replacedInvitationId").asString()).isEqualTo(old.id().toString());
        assertThat(details.get("email").asString()).isEqualTo(KAMAL);
        assertThat(details.toString()).doesNotContain(fresh.token()).doesNotContain(old.token());
    }

    @Test
    void resendOfAnExpiredPendingInvitationMarksItExpired() throws Exception {
        Issued old = issuedCashier(KAMAL);
        expire(old.id());

        perform(Persona.OWNER_A, post(RESEND, tenantA, old.id())).andExpect(status().isCreated());

        assertThat(storedStatus(old.id())).isEqualTo("EXPIRED");
        assertThat(count("select count(*) from user_invitations where status = 'PENDING'")).isEqualTo(1);
    }

    @Test
    void resendAndRevokeOfANonPendingInvitationAre409() throws Exception {
        Issued revoked = issuedCashier("revoked@example.lk");
        perform(Persona.OWNER_A, post(REVOKE, tenantA, revoked.id())).andExpect(status().isNoContent());
        Issued accepted = issuedCashier("accepted@example.lk");
        markAccepted(accepted.id());
        Issued expired = issuedCashier("expired@example.lk");
        expire(expired.id());

        for (UUID id : List.of(revoked.id(), accepted.id())) {
            perform(Persona.OWNER_A, post(RESEND, tenantA, id)).andExpect(problem(409, "INVITATION_NOT_PENDING"));
            perform(Persona.OWNER_A, post(REVOKE, tenantA, id)).andExpect(problem(409, "INVITATION_NOT_PENDING"));
        }
        perform(Persona.OWNER_A, post(REVOKE, tenantA, expired.id())).andExpect(problem(409, "INVITATION_NOT_PENDING"));

        assertThat(storedStatus(revoked.id())).isEqualTo("REVOKED");
        assertThat(storedStatus(accepted.id())).isEqualTo("ACCEPTED");
        assertThat(storedStatus(expired.id())).isEqualTo("PENDING");
        assertThat(auditCount(RESENT)).isZero();
        assertThat(auditCount(REVOKED)).isEqualTo(1);
    }

    // ---------------------------------------------------------------- revoke

    @Test
    void revokeStopsTheLink_BR036() throws Exception {
        Issued issued = issuedCashier(KAMAL);

        perform(Persona.OWNER_A, post(REVOKE, tenantA, issued.id()))
            .andExpect(status().isNoContent())
            .andExpect(result -> assertThat(result.getResponse().getContentAsString()).isEmpty());

        assertThat(storedStatus(issued.id())).isEqualTo("REVOKED");
        preview(issued.token()).andExpect(problem(410, "INVITATION_NOT_ACTIVE"));
        assertThat(auditRow(REVOKED)).containsEntry("actor_user_id", userId(Persona.OWNER_A))
            .containsEntry("entity_id", issued.id()).containsEntry("tenant_id", tenantA);
        assertThat(auditDetails(REVOKED).get("email").asString()).isEqualTo(KAMAL);

        // A new invitation for the same email is allowed now.
        issuedCashier(KAMAL);
    }

    @Test
    void managerActsOnlyOnInvitationsInTheirScope_SRS25() throws Exception {
        Issued a2 = issued(Persona.OWNER_A, invite("a2@example.lk", "CASHIER", branchA2));
        Issued manager = issued(Persona.OWNER_A, invite("m@example.lk", "MANAGER", branchA1));
        Issued all = issued(Persona.OWNER_A, inviteAllBranches("all@example.lk", "CASHIER"));
        Issued own = issued(Persona.OWNER_A, invite("own@example.lk", "CASHIER", branchA1));

        for (Issued outOfScope : List.of(a2, manager, all)) {
            perform(Persona.MANAGER_A1, post(REVOKE, tenantA, outOfScope.id()))
                .andExpect(problem(403, "INVITATION_OUT_OF_SCOPE"));
            perform(Persona.MANAGER_A1, post(RESEND, tenantA, outOfScope.id()))
                .andExpect(problem(403, "INVITATION_OUT_OF_SCOPE"));
            assertThat(storedStatus(outOfScope.id())).isEqualTo("PENDING");
        }

        perform(Persona.MANAGER_A1, post(RESEND, tenantA, own.id())).andExpect(status().isCreated());
        assertThat(storedStatus(own.id())).isEqualTo("REVOKED");
        assertThat(auditRow(RESENT)).containsEntry("actor_user_id", userId(Persona.MANAGER_A1));
    }
}
