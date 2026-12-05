package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * The tenant always keeps an ACTIVE OWNER (FR-018, FR-019, issue #32). Not transactional: the
 * requests commit for real on their own threads.
 */
class MemberLastOwnerTest extends MemberTestSupport {

    @Autowired
    DataSource dataSource;

    /** A lone owner cannot remove themselves, and nobody else may touch an owner. */
    @Test
    void aSingleOwnerStaysAnOwner() throws Exception {
        UUID owner = membershipId(Persona.OWNER_A);

        update(Persona.OWNER_A, owner, body("status", "INACTIVE")).andExpect(problem(403, CANNOT_MODIFY_SELF));
        update(Persona.OWNER_A, owner, body("role", "MANAGER", "allBranches", true))
            .andExpect(problem(403, CANNOT_MODIFY_SELF));
        update(Persona.MANAGER_A1, owner, body("status", "INACTIVE")).andExpect(problem(403, MEMBER_OUT_OF_SCOPE));

        assertThat(activeOwners(tenantA)).isEqualTo(1);
        assertThat(membershipAuditCount()).isZero();

        // With a second owner, either may deactivate or demote the other: one active owner remains.
        Member second = createMember("owner.two@example.lk", tenantA, "OWNER", true, "ACTIVE");
        updated(Persona.OWNER_A, second.membershipId(), body("status", "INACTIVE"));
        assertThat(activeOwners(tenantA)).isEqualTo(1);
        // An INACTIVE owner does not count: demoting it is not a last-owner question.
        updated(Persona.OWNER_A, second.membershipId(), body("role", "MANAGER", "allBranches", true));
        assertThat(activeOwners(tenantA)).isEqualTo(1);
    }

    /**
     * Two owners deactivate each other at the same moment. Both requests are held on the owner rows
     * (locked here from another connection) until both wait, so the second really runs after the first
     * committed: exactly one succeeds, the other is 409 LAST_OWNER, and one active owner remains.
     */
    @Test
    void twoOwnersDeactivatingEachOtherAtOnce_LeaveOneOwner() throws Exception {
        raceTwoOwners(body("status", "INACTIVE"), MemberTestSupport.DEACTIVATED);
    }

    @Test
    void twoOwnersDemotingEachOtherAtOnce_LeaveOneOwner() throws Exception {
        raceTwoOwners(body("role", "MANAGER", "allBranches", true), MemberTestSupport.ROLE_CHANGED);
    }

    private void raceTwoOwners(Map<String, Object> change, String action) throws Exception {
        Member second = createMember("owner.two@example.lk", tenantA, "OWNER", true, "ACTIVE");
        UUID first = membershipId(Persona.OWNER_A);
        String firstToken = token(Persona.OWNER_A);
        String secondToken = login(second.email()).accessToken();

        List<MockHttpServletResponse> responses;
        try (Connection blocker = dataSource.getConnection()) {
            blocker.setAutoCommit(false);
            try (PreparedStatement lock = blocker.prepareStatement(
                    "select id from tenant_memberships where id in (?, ?) order by id for update")) {
                lock.setObject(1, first);
                lock.setObject(2, second.membershipId());
                lock.executeQuery().close();
            }
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                List<Future<MockHttpServletResponse>> futures = List.of(
                    pool.submit(request(firstToken, second.membershipId(), change)),
                    pool.submit(request(secondToken, first, change)));
                awaitLockWaiters(2);
                blocker.commit();
                responses = List.of(futures.get(0).get(30, TimeUnit.SECONDS), futures.get(1).get(30, TimeUnit.SECONDS));
            } finally {
                pool.shutdownNow();
            }
        }

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(200, 409);
        MockHttpServletResponse refused = responses.stream().filter(r -> r.getStatus() == 409).findFirst().orElseThrow();
        assertThat(JSON.readTree(refused.getContentAsString()).get("code").asString()).isEqualTo("LAST_OWNER");
        assertThat(activeOwners(tenantA)).isEqualTo(1);
        assertThat(auditCount(action)).isEqualTo(1);   // the refused change was rolled back with its audit row
        assertThat(membershipAuditCount()).isEqualTo(1);
    }

    private Callable<MockHttpServletResponse> request(String accessToken, UUID target, Map<String, Object> change) {
        return () -> mvc.perform(json(patch(MEMBER, tenantA, target), change)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andReturn().getResponse();
    }

    /** Waits until {@code waiters} transactions are blocked on a lock held by another one. */
    private void awaitLockWaiters(int waiters) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (count("select count(*) from pg_locks where not granted") < waiters) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("The two requests never waited on the owner locks");
            }
            Thread.sleep(20);
        }
    }
}
