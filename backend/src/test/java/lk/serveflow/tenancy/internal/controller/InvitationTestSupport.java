package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/** Requests, data and checks shared by the staff-invitation tests (FR-074, BR-036, issue #31). */
abstract class InvitationTestSupport extends TenantIsolationTest {

    static final String INVITATIONS = "/api/v1/tenants/{tenantId}/invitations";
    static final String RESEND = INVITATIONS + "/{invitationId}/resend";
    static final String REVOKE = INVITATIONS + "/{invitationId}/revoke";
    static final String PREVIEW = "/api/v1/invitations/{token}";
    static final String ACCEPT = "/api/v1/invitations/{token}/accept";
    static final String URL_PREFIX = "http://localhost:3000/invitations/";

    static final String KAMAL = "kamal@example.lk";
    static final String NEW_PASSWORD = "kamal-password-1";

    static final String ISSUED = "INVITATION_ISSUED";
    static final String RESENT = "INVITATION_RESENT";
    static final String REVOKED = "INVITATION_REVOKED";
    static final String ACCEPTED = "INVITATION_ACCEPTED";
    static final String MEMBERSHIP_CREATED = "MEMBERSHIP_CREATED";
    static final String MEMBERSHIP_REACTIVATED = "MEMBERSHIP_REACTIVATED";

    // ---------------------------------------------------------------- bodies

    static Map<String, Object> body(Object... keysAndValues) {
        Map<String, Object> body = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            body.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return body;
    }

    /** An issue body restricted to {@code branches} ({@code allBranches: false}). */
    static Map<String, Object> invite(String email, String role, UUID... branches) {
        return body("email", email, "role", role, "allBranches", false, "branchIds", List.of(branches));
    }

    static Map<String, Object> inviteAllBranches(String email, String role) {
        return body("email", email, "role", role, "allBranches", true);
    }

    static Map<String, Object> newAccount() {
        return body("fullName", "Kamal Silva", "password", NEW_PASSWORD, "phone", "+94771234567");
    }

    // -------------------------------------------------------------- requests

    ResultActions issue(Persona persona, Map<String, Object> body) throws Exception {
        return performJson(persona, post(INVITATIONS, tenantA), body);
    }

    /** Issues as {@code persona} in tenant A and expects 201. */
    Issued issued(Persona persona, Map<String, Object> body) throws Exception {
        String json = issue(persona, body).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return Issued.of(JSON.readTree(json));
    }

    /** Issues a CASHIER invitation for {@code email} into A1 as OWNER_A. */
    Issued issuedCashier(String email) throws Exception {
        return issued(Persona.OWNER_A, invite(email, "CASHIER", branchA1));
    }

    ResultActions preview(String token) throws Exception {
        return mvc.perform(get(PREVIEW, token));
    }

    ResultActions acceptAnonymously(String token, Map<String, Object> body) throws Exception {
        var request = post(ACCEPT, token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body));
        }
        return mvc.perform(request);
    }

    /** Accept with an access token and no body. */
    ResultActions acceptWithToken(String token, String accessToken) throws Exception {
        return mvc.perform(post(ACCEPT, token).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    /** Runs {@code tasks} at the same time on real threads and returns their responses. */
    @SafeVarargs
    final List<MockHttpServletResponse> concurrently(Callable<MockHttpServletResponse>... tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.length);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
            for (Callable<MockHttpServletResponse> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<MockHttpServletResponse> responses = new ArrayList<>();
            for (Future<MockHttpServletResponse> future : futures) {
                responses.add(future.get(30, TimeUnit.SECONDS));
            }
            return responses;
        } finally {
            pool.shutdownNow();
        }
    }

    // ------------------------------------------------------------------ data

    /** The issue/resend response. */
    record Issued(UUID id, String token, String inviteUrl, JsonNode json) {
        static Issued of(JsonNode json) {
            String url = json.get("inviteUrl").asString();
            assertThat(url).startsWith(URL_PREFIX);
            return new Issued(UUID.fromString(json.get("id").asString()), url.substring(URL_PREFIX.length()), url, json);
        }
    }

    String storedStatus(UUID invitationId) {
        return jdbc.queryForObject("select status from user_invitations where id = ?", String.class, invitationId);
    }

    /** Moves the invitation's expiry just before the clock's now: a PENDING row past expiry (BR-036). */
    void expire(UUID invitationId) {
        jdbc.update("update user_invitations set expires_at = ? where id = ?",
            Timestamp.from(clock.instant().minus(Duration.ofSeconds(1))), invitationId);
    }

    void setBranchStatus(UUID branchId, String status) {
        jdbc.update("update branches set status = ? where id = ?", status, branchId);
    }

    int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    int auditCount(String action) {
        return count("select count(*) from audit_logs where action = ?", action);
    }

    /** Audit {@code details} of the only entry with {@code action}. */
    JsonNode auditDetails(String action) {
        return JSON.readTree(jdbc.queryForObject("select details::text from audit_logs where action = ?",
            String.class, action));
    }

    Map<String, Object> auditRow(String action) {
        return jdbc.queryForMap("select tenant_id, actor_user_id, entity_type, entity_id from audit_logs where action = ?",
            action);
    }

    List<UUID> branchIdsOf(UUID membershipId) {
        return jdbc.queryForList("select branch_id from branch_memberships where membership_id = ?",
            UUID.class, membershipId);
    }
}
