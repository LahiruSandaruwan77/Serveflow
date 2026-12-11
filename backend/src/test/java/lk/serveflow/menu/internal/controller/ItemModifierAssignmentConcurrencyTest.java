package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.List;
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
 * Two replacements of one item's modifier groups at the same moment (FR-078, issue #34). Not
 * transactional: the requests commit for real on their own threads. Both are held on the item row (locked
 * here from another connection) until both wait, so they really overlap. The result must be one of the
 * two lists, never a mix and never a unique-constraint 500.
 */
class ItemModifierAssignmentConcurrencyTest extends MenuTestSupport {

    @Autowired
    DataSource dataSource;

    @Test
    void twoReplacementsAtOnceGiveOneOfTheTwoListsNeverAMix() throws Exception {
        UUID burgers = insertCategory(tenantA, restaurantA, "Burgers", 1);
        UUID smash = insertItem(tenantA, restaurantA, burgers, "Classic Smash", "1450.00", 1);
        List<UUID> groups = List.of(insertGroup(tenantA, restaurantA, "A", 0, 1),
            insertGroup(tenantA, restaurantA, "B", 0, 1), insertGroup(tenantA, restaurantA, "C", 0, 1),
            insertGroup(tenantA, restaurantA, "D", 0, 1));
        attach(tenantA, restaurantA, smash, groups.get(0), 1);
        attach(tenantA, restaurantA, smash, groups.get(1), 2);
        // Overlapping lists: both keep some groups and drop or add others.
        List<UUID> first = List.of(groups.get(1), groups.get(2), groups.get(0));
        List<UUID> second = List.of(groups.get(3), groups.get(1));
        String ownerToken = token(Persona.OWNER_A);
        String managerToken = token(Persona.MANAGER_A1);

        List<MockHttpServletResponse> responses;
        try (Connection blocker = dataSource.getConnection()) {
            blocker.setAutoCommit(false);
            try (PreparedStatement lock = blocker.prepareStatement("select id from menu_items where id = ? for update")) {
                lock.setObject(1, smash);
                lock.executeQuery().close();
            }
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                List<Future<MockHttpServletResponse>> futures = List.of(
                    pool.submit(request(ownerToken, smash, first)), pool.submit(request(managerToken, smash, second)));
                awaitLockWaiters(2);
                blocker.commit();
                responses = List.of(futures.get(0).get(30, TimeUnit.SECONDS), futures.get(1).get(30, TimeUnit.SECONDS));
            } finally {
                pool.shutdownNow();
            }
        }

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        List<UUID> result = jdbc.queryForList("select modifier_group_id from item_modifier_groups "
            + "where menu_item_id = ? order by display_order", UUID.class, smash);
        assertThat(result).isIn(first, second);
        assertThat(jdbc.queryForList("select display_order from item_modifier_groups where menu_item_id = ? "
            + "order by display_order", Integer.class, smash)).isEqualTo(
                result.size() == 3 ? List.of(1, 2, 3) : List.of(1, 2));
    }

    private Callable<MockHttpServletResponse> request(String accessToken, UUID itemId, List<UUID> groupIds) {
        return () -> mvc.perform(json(put(ITEM_GROUPS, tenantA, restaurantA, itemId), body("groupIds", groupIds))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andReturn().getResponse();
    }

    /** Waits until {@code waiters} transactions are blocked on a lock held by another one. */
    private void awaitLockWaiters(int waiters) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (count("select count(*) from pg_locks where not granted") < waiters) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("The two requests never waited on the item lock");
            }
            Thread.sleep(20);
        }
    }
}
