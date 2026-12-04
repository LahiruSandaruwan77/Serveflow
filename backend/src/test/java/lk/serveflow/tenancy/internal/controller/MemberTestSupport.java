package lk.serveflow.tenancy.internal.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/** Requests, data and checks shared by the staff-member tests (FR-016–FR-019, FR-075, issue #32). */
abstract class MemberTestSupport extends TenantIsolationTest {

    static final String MEMBERS = "/api/v1/tenants/{tenantId}/members";
    static final String MEMBER = MEMBERS + "/{membershipId}";
    static final String RESET = MEMBER + "/password-reset";
    static final String RESET_URL_PREFIX = "http://localhost:3000/reset-password/";

    static final String ROLE_CHANGED = "MEMBERSHIP_ROLE_CHANGED";
    static final String BRANCHES_CHANGED = "MEMBERSHIP_BRANCHES_CHANGED";
    static final String DEACTIVATED = "MEMBERSHIP_DEACTIVATED";
    static final String ACTIVATED = "MEMBERSHIP_ACTIVATED";
    static final String RESET_ISSUED = "PASSWORD_RESET_ISSUED";
    static final List<String> MEMBERSHIP_ACTIONS = List.of(ROLE_CHANGED, BRANCHES_CHANGED, DEACTIVATED, ACTIVATED);

    static final String MEMBER_NOT_FOUND = "MEMBER_NOT_FOUND";
    static final String MEMBER_OUT_OF_SCOPE = "MEMBER_OUT_OF_SCOPE";
    static final String CANNOT_MODIFY_SELF = "CANNOT_MODIFY_SELF";
    static final String ROLE_NOT_ALLOWED = "ROLE_NOT_ALLOWED";
    static final String BRANCH_ASSIGNMENT_REQUIRED = "BRANCH_ASSIGNMENT_REQUIRED";

    // ---------------------------------------------------------------- bodies

    static Map<String, Object> body(Object... keysAndValues) {
        Map<String, Object> body = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            body.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return body;
    }

    // -------------------------------------------------------------- requests

    ResultActions update(Persona persona, UUID membershipId, Map<String, Object> body) throws Exception {
        return performJson(persona, patch(MEMBER, tenantA, membershipId), body);
    }

    /** Updates as {@code persona} in tenant A and expects 200. */
    JsonNode updated(Persona persona, UUID membershipId, Map<String, Object> body) throws Exception {
        return JSON.readTree(update(persona, membershipId, body).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString());
    }

    ResultActions reset(Persona persona, UUID membershipId) throws Exception {
        return perform(persona, post(RESET, tenantA, membershipId));
    }

    /** The list of tenant A as {@code persona}, with query parameters as name/value pairs; expects 200. */
    JsonNode list(Persona persona, String... params) throws Exception {
        var request = get(MEMBERS, tenantA);
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return JSON.readTree(perform(persona, request).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString());
    }

    /** The {@code email}s of a list page's items, in order. */
    static List<String> emails(JsonNode page) {
        return page.get("items").values().stream().map(item -> item.get("email").asString()).toList();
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

    int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    int auditCount(String action) {
        return count("select count(*) from audit_logs where action = ?", action);
    }

    int membershipAuditCount() {
        return count("select count(*) from audit_logs where action in (?, ?, ?, ?)", MEMBERSHIP_ACTIONS.toArray());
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

    Map<String, Object> membershipRow(UUID membershipId) {
        return jdbc.queryForMap("select role, all_branches, status from tenant_memberships where id = ?", membershipId);
    }

    List<UUID> branchIdsOf(UUID membershipId) {
        return jdbc.queryForList("select branch_id from branch_memberships where membership_id = ?",
            UUID.class, membershipId);
    }

    List<UUID> branchMembershipRowIds(UUID membershipId) {
        return jdbc.queryForList("select id from branch_memberships where membership_id = ?", UUID.class, membershipId);
    }

    int activeOwners(UUID tenantId) {
        return count("select count(*) from tenant_memberships where tenant_id = ? and role = 'OWNER' and status = 'ACTIVE'",
            tenantId);
    }

    void setBranchStatus(UUID branchId, String status) {
        jdbc.update("update branches set status = ? where id = ?", status, branchId);
    }

    int resetTokens(UUID userId) {
        return count("select count(*) from password_reset_tokens where user_id = ?", userId);
    }

    /** The token at the end of a {@code resetUrl}. */
    static String tokenOf(String resetUrl) {
        return resetUrl.substring(RESET_URL_PREFIX.length());
    }
}
