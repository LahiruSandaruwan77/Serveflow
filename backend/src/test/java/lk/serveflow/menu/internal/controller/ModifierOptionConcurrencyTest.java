package lk.serveflow.menu.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

/**
 * Concurrent changes to one modifier group (FR-077, issue #34). Not transactional: the requests commit for
 * real on their own threads. Both are held on the group row (locked here from another connection) until
 * both wait, so they really overlap.
 */
class ModifierOptionConcurrencyTest extends MenuTestSupport {

    @Autowired
    DataSource dataSource;

    /**
     * A required group (min 1) with two active options; two requests deactivate the two different options
     * at the same moment. Each locks the group and then counts, so exactly one succeeds and the other gets
     * 422: one option always stays active.
     */
    @Test
    void twoDeactivationsOfTheLastTwoOptionsAtOnce_oneSucceedsAndOneOptionStaysActive() throws Exception {
        JsonNode group = group(restaurantA, "Size", 1, 1, List.of(option("Regular", 0), option("Large", 250)));
        UUID groupId = id(group);
        List<UUID> optionIds = optionIds(group);

        List<MockHttpServletResponse> responses = racing(groupId,
            request(token(Persona.OWNER_A), json(patch(OPTION, tenantA, restaurantA, groupId, optionIds.get(0)),
                body("isActive", false))),
            request(token(Persona.MANAGER_A1), json(patch(OPTION, tenantA, restaurantA, groupId, optionIds.get(1)),
                body("isActive", false))));

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(200, 422);
        MockHttpServletResponse refused = responses.get(0).getStatus() == 422 ? responses.get(0) : responses.get(1);
        assertThat(refused.getContentAsString()).contains(GROUP_MIN_EXCEEDS_OPTIONS);
        assertThat(count("select count(*) from modifier_options where modifier_group_id = ? and is_active", groupId))
            .isEqualTo(1);
    }

    /** Two option reorders of one group at the same moment give one of the two orders, never a mix. */
    @Test
    void twoOptionReordersAtOnceGiveOneOfTheTwoOrders() throws Exception {
        JsonNode group = group(restaurantA, "Size", 0, 1, List.of(option("A", 0), option("B", 0), option("C", 0),
            option("D", 0)));
        UUID groupId = id(group);
        List<UUID> ids = optionIds(group);
        List<UUID> first = List.of(ids.get(3), ids.get(2), ids.get(1), ids.get(0));
        List<UUID> second = List.of(ids.get(1), ids.get(3), ids.get(0), ids.get(2));

        List<MockHttpServletResponse> responses = racing(groupId,
            request(token(Persona.OWNER_A), json(put(OPTION_ORDER, tenantA, restaurantA, groupId),
                body("orderedIds", first))),
            request(token(Persona.MANAGER_A1), json(put(OPTION_ORDER, tenantA, restaurantA, groupId),
                body("orderedIds", second))));

        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        List<UUID> result = jdbc.queryForList("select id from modifier_options where modifier_group_id = ? "
            + "order by display_order, id", UUID.class, groupId);
        assertThat(result).isIn(first, second);
        assertThat(jdbc.queryForList("select display_order from modifier_options where modifier_group_id = ? "
            + "order by display_order", Integer.class, groupId)).containsExactly(1, 2, 3, 4);
    }

    /** Runs both requests while the group row is locked, releases it once both wait, returns both responses. */
    private List<MockHttpServletResponse> racing(UUID groupId, Callable<MockHttpServletResponse> one,
                                                 Callable<MockHttpServletResponse> two) throws Exception {
        try (Connection blocker = dataSource.getConnection()) {
            blocker.setAutoCommit(false);
            try (PreparedStatement lock = blocker.prepareStatement(
                    "select id from modifier_groups where id = ? for update")) {
                lock.setObject(1, groupId);
                lock.executeQuery().close();
            }
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                List<Future<MockHttpServletResponse>> futures = List.of(pool.submit(one), pool.submit(two));
                awaitLockWaiters(2);
                blocker.commit();
                return List.of(futures.get(0).get(30, TimeUnit.SECONDS), futures.get(1).get(30, TimeUnit.SECONDS));
            } finally {
                pool.shutdownNow();
            }
        }
    }

    private Callable<MockHttpServletResponse> request(String accessToken, MockHttpServletRequestBuilder request) {
        return () -> mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andReturn().getResponse();
    }

    /** Waits until {@code waiters} transactions are blocked on a lock held by another one. */
    private void awaitLockWaiters(int waiters) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (count("select count(*) from pg_locks where not granted") < waiters) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("The two requests never waited on the group lock");
            }
            Thread.sleep(20);
        }
    }
}
