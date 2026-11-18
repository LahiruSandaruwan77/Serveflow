package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import lk.serveflow.AuthIntegrationTest;
import org.junit.jupiter.api.Test;

/** {@code GET /api/v1/me} (FR-008, FR-070, BR-004, issue #15). */
class MeControllerTest extends AuthIntegrationTest {

    private static final String EMAIL = "nimal@example.lk";

    @Test
    void returnsTheUserAndActiveMembershipsOnly_FR070() throws Exception {
        UUID userId = createUser(EMAIL);
        UUID otherUser = createUser("kamal@example.lk");

        UUID zeta = tenant("Zeta Foods", "zeta-foods", "ACTIVE");
        membership(zeta, userId, "OWNER", true, "ACTIVE");

        // Suspended tenant, branch-restricted CASHIER: listed with its status and branches (BR-004).
        UUID alpha = tenant("Alpha Eats", "alpha-eats", "SUSPENDED");
        UUID alphaRestaurant = restaurant(alpha);
        UUID branchB = branch(alpha, alphaRestaurant, "BB");
        UUID branchA = branch(alpha, alphaRestaurant, "AA");
        branch(alpha, alphaRestaurant, "CC");   // not assigned
        UUID cashier = membership(alpha, userId, "CASHIER", false, "ACTIVE");
        branchMembership(alpha, cashier, branchA);
        branchMembership(alpha, cashier, branchB);

        // Inactive membership: not listed (FR-008).
        UUID gone = tenant("Gone Grill", "gone-grill", "ACTIVE");
        membership(gone, userId, "MANAGER", true, "INACTIVE");

        // Someone else's membership: not listed.
        UUID other = tenant("Other Place", "other-place", "ACTIVE");
        membership(other, otherUser, "OWNER", true, "ACTIVE");

        List<String> expectedBranches = Stream.of(branchA, branchB).map(UUID::toString).sorted().toList();

        me(login(EMAIL).accessToken())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", aMapWithSize(6)))
            .andExpect(jsonPath("$.id").value(userId.toString()))
            .andExpect(jsonPath("$.email").value(EMAIL))
            .andExpect(jsonPath("$.fullName").value("Nimal Perera"))
            .andExpect(jsonPath("$.platformRole").value("NONE"))
            .andExpect(jsonPath("$.mustChangePassword").value(false))
            .andExpect(jsonPath("$.memberships", hasSize(2)))
            // ordered by tenant name
            .andExpect(jsonPath("$.memberships[0]", aMapWithSize(7)))
            .andExpect(jsonPath("$.memberships[0].tenantId").value(alpha.toString()))
            .andExpect(jsonPath("$.memberships[0].tenantName").value("Alpha Eats"))
            .andExpect(jsonPath("$.memberships[0].tenantSlug").value("alpha-eats"))
            .andExpect(jsonPath("$.memberships[0].tenantStatus").value("SUSPENDED"))
            .andExpect(jsonPath("$.memberships[0].role").value("CASHIER"))
            .andExpect(jsonPath("$.memberships[0].allBranches").value(false))
            .andExpect(jsonPath("$.memberships[0].branchIds", contains(expectedBranches.toArray())))
            .andExpect(jsonPath("$.memberships[1].tenantId").value(zeta.toString()))
            .andExpect(jsonPath("$.memberships[1].tenantStatus").value("ACTIVE"))
            .andExpect(jsonPath("$.memberships[1].role").value("OWNER"))
            .andExpect(jsonPath("$.memberships[1].allBranches").value(true))
            .andExpect(jsonPath("$.memberships[1].branchIds", empty()));
    }

    @Test
    void userWithoutMembershipsGetsAnEmptyList() throws Exception {
        createUser(EMAIL);
        me(login(EMAIL).accessToken())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.memberships", empty()));
    }

    @Test
    void reportsPlatformRoleAndMustChangePassword() throws Exception {
        UUID userId = createUser(EMAIL);
        jdbc.update("update users set platform_role = 'SUPER_ADMIN', must_change_password = true where id = ?", userId);

        me(login(EMAIL).accessToken())
            .andExpect(jsonPath("$.platformRole").value("SUPER_ADMIN"))
            .andExpect(jsonPath("$.mustChangePassword").value(true));
    }

    @Test
    void userDeactivatedAfterLoginGets403_FR008() throws Exception {
        UUID userId = createUser(EMAIL);
        String token = login(EMAIL).accessToken();
        setUserStatus(userId, "INACTIVE");

        me(token)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));
    }

    @Test
    void tokenForAUserThatNoLongerExistsGets401() throws Exception {
        UUID userId = createUser(EMAIL);
        String token = login(EMAIL).accessToken();
        jdbc.update("delete from audit_logs");
        jdbc.update("delete from users where id = ?", userId);

        me(token)
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void neverReturnsThePasswordHash_NFR008() throws Exception {
        createUser(EMAIL);
        String body = me(login(EMAIL).accessToken()).andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain(passwordHash())
            .doesNotContainIgnoringCase("passwordHash").doesNotContainIgnoringCase("password_hash");
    }

    // ------------------------------------------------------------------ data

    private UUID tenant(String name, String slug, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into tenants (id, name, slug, status, currency_code, timezone)
            values (?, ?, ?, ?, 'LKR', 'Asia/Colombo')
            """, id, name, slug, status);
        return id;
    }

    private UUID restaurant(UUID tenantId) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into restaurants (id, tenant_id, name) values (?, ?, 'Main')", id, tenantId);
        return id;
    }

    private UUID branch(UUID tenantId, UUID restaurantId, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into branches (id, tenant_id, restaurant_id, name, code, timezone)
            values (?, ?, ?, ?, ?, 'Asia/Colombo')
            """, id, tenantId, restaurantId, "Branch " + code, code);
        return id;
    }

    private UUID membership(UUID tenantId, UUID userId, String role, boolean allBranches, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into tenant_memberships (id, tenant_id, user_id, role, all_branches, status)
            values (?, ?, ?, ?, ?, ?)
            """, id, tenantId, userId, role, allBranches, status);
        return id;
    }

    private void branchMembership(UUID tenantId, UUID membershipId, UUID branchId) {
        jdbc.update("insert into branch_memberships (id, tenant_id, membership_id, branch_id) values (?, ?, ?, ?)",
            UUID.randomUUID(), tenantId, membershipId, branchId);
    }
}
