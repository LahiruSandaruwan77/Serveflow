package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import lk.serveflow.AfterCommitEvents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;

/**
 * Simultaneous first writes to one branch row (FR-024, issue #35). Not transactional: the requests commit
 * for real on their own threads. A blocker connection inserts the row without committing, so every request
 * finds no row and then waits in {@code INSERT … ON CONFLICT DO NOTHING}; once all of them wait, the blocker
 * rolls back and they race to create the row for real. None may fail on {@code uq_branch_menu_items}.
 */
class BranchMenuConcurrencyTest extends MenuTestSupport {

    private static final int REQUESTS = 6;

    @Autowired
    DataSource dataSource;

    @Autowired
    AfterCommitEvents events;

    private UUID classic;

    @BeforeEach
    void seedMenu() {
        classic = insertItem(tenantA, restaurantA, insertCategory(tenantA, restaurantA, "Burgers", 1), "Classic Smash",
            "1450.00", 1);
        events.clear();
    }

    @Test
    void simultaneousSoldOutTogglesOnAMissingRowCreateOneRowAndOneChange() throws Exception {
        List<MockHttpServletResponse> responses = racing(i -> false);

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(200);
        assertThat(branchRowCount()).isEqualTo(1);
        assertThat(count("select count(*) from branch_menu_items where is_available = false")).isEqualTo(1);
        // Only the first to lock the row changed anything; the others found it sold out already.
        assertThat(auditCount(AVAILABILITY_CHANGED)).isEqualTo(1);
        assertThat(events.itemAvailabilityChanged()).hasSize(1);
    }

    /**
     * Requests alternating sold out and available: whatever order they run in, the audit entries form one
     * chain from the missing row's {@code true}: each old value is the previous request's new value, so the
     * changes alternate, and the stored value is the last one written.
     */
    @Test
    void simultaneousAlternatingTogglesLeaveOneRowAndAConsistentAuditChain() throws Exception {
        List<MockHttpServletResponse> responses = racing(i -> i % 2 == 0);

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(200);
        assertThat(branchRowCount()).isEqualTo(1);
        List<Map<String, Object>> audit = jdbc.queryForList("select details::text as details from audit_logs "
            + "where action = ?", AVAILABILITY_CHANGED);
        int toSoldOut = 0;
        int toAvailable = 0;
        for (Map<String, Object> row : audit) {
            JsonNode details = JSON.readTree((String) row.get("details"));
            boolean oldValue = details.get("oldIsAvailable").asBoolean();
            boolean newValue = details.get("newIsAvailable").asBoolean();
            assertThat(newValue).isNotEqualTo(oldValue);
            if (newValue) {
                toAvailable++;
            } else {
                toSoldOut++;
            }
        }
        // A chain starting at true alternates false, true, false …: one more (or as many) to sold out.
        assertThat(toSoldOut - toAvailable).isBetween(0, 1);
        assertThat(toSoldOut).isPositive();
        boolean stored = jdbc.queryForObject("select is_available from branch_menu_items", Boolean.class);
        assertThat(stored).isEqualTo(toSoldOut == toAvailable);
        assertThat(events.itemAvailabilityChanged()).hasSize(audit.size());
    }

    private interface Value {
        boolean of(int request);
    }

    /** Sends {@value #REQUESTS} availability requests while an uncommitted insert of the row blocks them. */
    private List<MockHttpServletResponse> racing(Value value) throws Exception {
        List<Callable<MockHttpServletResponse>> requests = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            Persona persona = i % 2 == 0 ? Persona.OWNER_A : Persona.CASHIER_A1;
            String accessToken = token(persona);
            boolean available = value.of(i);
            requests.add(() -> mvc.perform(json(put(BRANCH_MENU_AVAILABILITY, tenantA, branchA1, classic),
                    body("isAvailable", available)).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andReturn().getResponse());
        }
        try (Connection blocker = dataSource.getConnection()) {
            blocker.setAutoCommit(false);
            try (PreparedStatement insert = blocker.prepareStatement("""
                    insert into branch_menu_items (id, tenant_id, restaurant_id, branch_id, menu_item_id)
                    values (?, ?, ?, ?, ?)
                    """)) {
                insert.setObject(1, UUID.randomUUID());
                insert.setObject(2, tenantA);
                insert.setObject(3, restaurantA);
                insert.setObject(4, branchA1);
                insert.setObject(5, classic);
                insert.executeUpdate();
            }
            ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
            try {
                List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
                for (Callable<MockHttpServletResponse> request : requests) {
                    futures.add(pool.submit(request));
                }
                awaitLockWaiters(REQUESTS);
                blocker.rollback();
                List<MockHttpServletResponse> responses = new ArrayList<>();
                for (Future<MockHttpServletResponse> future : futures) {
                    responses.add(future.get(30, TimeUnit.SECONDS));
                }
                return responses;
            } finally {
                pool.shutdownNow();
            }
        }
    }

    /** Waits until {@code waiters} transactions are blocked on a lock held by another one. */
    private void awaitLockWaiters(int waiters) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (count("select count(*) from pg_locks where not granted") < waiters) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("The requests never waited on the uncommitted insert");
            }
            Thread.sleep(20);
        }
    }
}
