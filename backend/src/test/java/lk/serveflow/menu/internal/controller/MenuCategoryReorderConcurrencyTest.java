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
 * Two reorders of one restaurant at the same moment (FR-021, issue #33). Not transactional: the requests
 * commit for real on their own threads. Both are held on the category rows (locked here from another
 * connection) until both wait, so they really overlap; the result must be one of the two orders, never
 * a mix.
 */
class MenuCategoryReorderConcurrencyTest extends MenuTestSupport {

    @Autowired
    DataSource dataSource;

    @Test
    void twoReordersAtOnceGiveOneOfTheTwoOrdersNeverAMix() throws Exception {
        List<UUID> ids = List.of(category(restaurantA, "A"), category(restaurantA, "B"), category(restaurantA, "C"),
            category(restaurantA, "D"));
        List<UUID> first = List.of(ids.get(3), ids.get(2), ids.get(1), ids.get(0));
        List<UUID> second = List.of(ids.get(1), ids.get(3), ids.get(0), ids.get(2));
        String ownerToken = token(Persona.OWNER_A);
        String managerToken = token(Persona.MANAGER_A1);

        List<MockHttpServletResponse> responses;
        try (Connection blocker = dataSource.getConnection()) {
            blocker.setAutoCommit(false);
            try (PreparedStatement lock = blocker.prepareStatement(
                    "select id from menu_categories where restaurant_id = ? order by id for update")) {
                lock.setObject(1, restaurantA);
                lock.executeQuery().close();
            }
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                List<Future<MockHttpServletResponse>> futures = List.of(
                    pool.submit(request(ownerToken, first)), pool.submit(request(managerToken, second)));
                awaitLockWaiters(2);
                blocker.commit();
                responses = List.of(futures.get(0).get(30, TimeUnit.SECONDS), futures.get(1).get(30, TimeUnit.SECONDS));
            } finally {
                pool.shutdownNow();
            }
        }

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        List<UUID> result = jdbc.queryForList(
            "select id from menu_categories where restaurant_id = ? order by display_order, id", UUID.class, restaurantA);
        assertThat(result).isIn(first, second);
        assertThat(jdbc.queryForList("select display_order from menu_categories where restaurant_id = ? "
            + "order by display_order", Integer.class, restaurantA)).containsExactly(1, 2, 3, 4);
    }

    private Callable<MockHttpServletResponse> request(String accessToken, List<UUID> order) {
        return () -> mvc.perform(json(put(CATEGORY_ORDER, tenantA, restaurantA), body("orderedIds", order))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andReturn().getResponse();
    }

    /** Waits until {@code waiters} transactions are blocked on a lock held by another one. */
    private void awaitLockWaiters(int waiters) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (count("select count(*) from pg_locks where not granted") < waiters) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("The two reorders never waited on the category locks");
            }
            Thread.sleep(20);
        }
    }
}
