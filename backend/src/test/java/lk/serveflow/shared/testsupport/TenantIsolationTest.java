package lk.serveflow.shared.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;

import lk.serveflow.AuthIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Base for tenant-isolation tests of any tenant-scoped endpoint (NFR-035, BR-001, BR-004, issue #16).
 * Extend it, build requests for your endpoint, and call the {@code assert…} helpers.
 *
 * <p>Before each test the database is emptied ({@code DatabaseCleaner}, via {@link AuthIntegrationTest})
 * and seeded directly with SQL, not through the API:
 *
 * <ul>
 *   <li><b>Tenant A</b> ({@link #tenantA}): restaurant {@link #restaurantA} with branches {@link #branchA1}
 *       ("A1 Colombo") and {@link #branchA2} ("A2 Kandy"), and, only when {@link #seedsSecondRestaurant()}
 *       is on, a second restaurant {@link #restaurantA2} with branch {@link #branchA3} ("A3 Negombo");
 *       {@link Persona#OWNER_A},
 *       {@link Persona#MANAGER_A1} and {@link Persona#CASHIER_A1} (both restricted to A1),
 *       {@link Persona#CASHIER_A2} (restricted to A2), {@link Persona#TWO_TENANT_CASHIER} (restricted to
 *       A1), {@link Persona#MANAGER_A3} (restricted to A3, so a manager of the other restaurant) and
 *       {@link Persona#INACTIVE_MEMBER_A} (all-branches MANAGER, membership INACTIVE).</li>
 *   <li><b>Tenant B</b> ({@link #tenantB}): restaurant {@link #restaurantB}, branch {@link #branchB1};
 *       {@link Persona#OWNER_B}, and {@link Persona#TWO_TENANT_CASHIER} again (restricted to B1).</li>
 *   <li><b>Suspended tenant</b> ({@link #suspendedTenant}) with branch {@link #suspendedBranch};
 *       {@link Persona#SUSPENDED_TENANT_OWNER}.</li>
 *   <li>{@link Persona#NO_MEMBERSHIP} and {@link Persona#SUPER_ADMIN}: no membership anywhere.</li>
 * </ul>
 *
 * <p>Every persona logs in with {@link AuthIntegrationTest#PASSWORD} through the real login endpoint;
 * {@link #token} caches the access token for the rest of the test.
 *
 * <p>Typical use for a new endpoint:
 *
 * <pre>{@code
 * assertOtherTenantGets404(tenant -> get("/api/v1/tenants/{t}/branches/{b}/tables", tenant, branchA1));
 * assertUnassignedBranchGets403((tenant, branch) -> get("/api/v1/tenants/{t}/branches/{b}/tables", tenant, branch));
 * assertOtherTenantsBranchGets404((tenant, branch) -> get("/api/v1/tenants/{t}/branches/{b}/tables", tenant, branch));
 * }</pre>
 */
public abstract class TenantIsolationTest extends AuthIntegrationTest {

    /** Seeded users. All are ACTIVE users; their memberships are described on each constant. */
    public enum Persona {
        /** OWNER of tenant A (all branches). */
        OWNER_A("owner.a@example.lk"),
        /** MANAGER of tenant A, restricted to branch A1. */
        MANAGER_A1("manager.a1@example.lk"),
        /** CASHIER of tenant A, restricted to branch A1. */
        CASHIER_A1("cashier.a1@example.lk"),
        /** CASHIER of tenant A, restricted to branch A2 (outside {@link #MANAGER_A1}'s scope). */
        CASHIER_A2("cashier.a2@example.lk"),
        /**
         * CASHIER in both tenants: in tenant A restricted to A1 ({@link #membershipId} is this one), in
         * tenant B restricted to B1 ({@link #twoTenantCashierMembershipB}). For FR-019 and FR-075.
         */
        TWO_TENANT_CASHIER("cashier.ab@example.lk"),
        /**
         * MANAGER of tenant A, restricted to branch A3 of the second restaurant {@link #restaurantA2}: a
         * manager of another restaurant for restaurant-level checks (decision D3). Has a membership only
         * when {@link TenantIsolationTest#seedsSecondRestaurant()} is on.
         */
        MANAGER_A3("manager.a3@example.lk"),
        /** MANAGER of tenant A with all branches, but the membership is INACTIVE. */
        INACTIVE_MEMBER_A("inactive.a@example.lk"),
        /** OWNER of tenant B (all branches). */
        OWNER_B("owner.b@example.lk"),
        /** OWNER of the SUSPENDED tenant. */
        SUSPENDED_TENANT_OWNER("owner.suspended@example.lk"),
        /** No membership in any tenant. */
        NO_MEMBERSHIP("nobody@example.lk"),
        /** {@code platform_role = SUPER_ADMIN}, no membership in any tenant (SRS 2.4.1). */
        SUPER_ADMIN("admin@serveflow.lk");

        public final String email;

        Persona(String email) {
            this.email = email;
        }
    }

    public static final String UNAUTHORIZED = "UNAUTHORIZED";
    public static final String FORBIDDEN = "FORBIDDEN";
    public static final String TENANT_NOT_FOUND = "TENANT_NOT_FOUND";
    public static final String TENANT_SUSPENDED = "TENANT_SUSPENDED";
    public static final String MEMBERSHIP_INACTIVE = "MEMBERSHIP_INACTIVE";
    public static final String BRANCH_NOT_FOUND = "BRANCH_NOT_FOUND";
    public static final String BRANCH_FORBIDDEN = "BRANCH_FORBIDDEN";
    public static final String RESTAURANT_NOT_FOUND = "RESTAURANT_NOT_FOUND";
    public static final String RESTAURANT_FORBIDDEN = "RESTAURANT_FORBIDDEN";

    protected UUID tenantA;
    protected UUID tenantB;
    protected UUID suspendedTenant;
    protected UUID restaurantA;
    /** Tenant A's second restaurant ("Pizza Palace"), with branch {@link #branchA3}. */
    protected UUID restaurantA2;
    protected UUID restaurantB;
    /** The restaurant of the suspended tenant. */
    protected UUID suspendedRestaurant;
    protected UUID branchA1;
    protected UUID branchA2;
    /** The only branch of {@link #restaurantA2}. */
    protected UUID branchA3;
    protected UUID branchB1;
    protected UUID suspendedBranch;
    /** {@link Persona#TWO_TENANT_CASHIER}'s membership in tenant B (restricted to B1). */
    protected UUID twoTenantCashierMembershipB;

    private final Map<Persona, UUID> userIds = new EnumMap<>(Persona.class);
    private final Map<Persona, UUID> membershipIds = new EnumMap<>(Persona.class);
    private final Map<Persona, String> tokens = new EnumMap<>(Persona.class);

    /** Runs after {@link AuthIntegrationTest}'s cleanup, so every test starts from exactly this data. */
    @BeforeEach
    void seedTenants() {
        for (Persona persona : Persona.values()) {
            userIds.put(persona, createUser(persona.email));
        }
        jdbc.update("update users set platform_role = 'SUPER_ADMIN' where id = ?", userId(Persona.SUPER_ADMIN));

        tenantA = insertTenant("Perera Foods", "perera-foods", "ACTIVE");
        restaurantA = insertRestaurant(tenantA, "Burger House");
        branchA1 = insertBranch(tenantA, restaurantA, "A1 Colombo", "A1");
        branchA2 = insertBranch(tenantA, restaurantA, "A2 Kandy", "A2");
        member(Persona.OWNER_A, tenantA, "OWNER", true, "ACTIVE");
        member(Persona.MANAGER_A1, tenantA, "MANAGER", false, "ACTIVE", branchA1);
        member(Persona.CASHIER_A1, tenantA, "CASHIER", false, "ACTIVE", branchA1);
        member(Persona.CASHIER_A2, tenantA, "CASHIER", false, "ACTIVE", branchA2);
        member(Persona.TWO_TENANT_CASHIER, tenantA, "CASHIER", false, "ACTIVE", branchA1);
        member(Persona.INACTIVE_MEMBER_A, tenantA, "MANAGER", true, "INACTIVE");
        if (seedsSecondRestaurant()) {
            restaurantA2 = insertRestaurant(tenantA, "Pizza Palace");
            branchA3 = insertBranch(tenantA, restaurantA2, "A3 Negombo", "A3-NEG");
            member(Persona.MANAGER_A3, tenantA, "MANAGER", false, "ACTIVE", branchA3);
        }

        tenantB = insertTenant("Silva Eats", "silva-eats", "ACTIVE");
        restaurantB = insertRestaurant(tenantB, "Rice and Curry");
        branchB1 = insertBranch(tenantB, restaurantB, "B1 Galle", "B1");
        member(Persona.OWNER_B, tenantB, "OWNER", true, "ACTIVE");
        twoTenantCashierMembershipB = insertMembership(userId(Persona.TWO_TENANT_CASHIER), tenantB, "CASHIER", false,
            "ACTIVE", branchB1);

        suspendedTenant = insertTenant("Closed Kitchen", "closed-kitchen", "SUSPENDED");
        suspendedRestaurant = insertRestaurant(suspendedTenant, "Closed Kitchen");
        suspendedBranch = insertBranch(suspendedTenant, suspendedRestaurant, "S1 Jaffna", "S1");
        member(Persona.SUSPENDED_TENANT_OWNER, suspendedTenant, "OWNER", true, "ACTIVE");
    }

    /**
     * Whether tenant A also gets {@link #restaurantA2}, {@link #branchA3} and {@link Persona#MANAGER_A3}'s
     * membership. Off by default, so tests that count tenant A's restaurants, branches or members are not
     * affected; restaurant-level tests (menu, modifiers) override it to return {@code true}. When off, the
     * MANAGER_A3 user exists without any membership and the two ids are {@code null}.
     */
    protected boolean seedsSecondRestaurant() {
        return false;
    }

    // ------------------------------------------------------------------ data

    protected UUID userId(Persona persona) {
        return userIds.get(persona);
    }

    /** The persona's membership id; {@code null} for personas without one. */
    protected UUID membershipId(Persona persona) {
        return membershipIds.get(persona);
    }

    protected void setMembershipStatus(Persona persona, String status) {
        jdbc.update("update tenant_memberships set status = ? where id = ?", status, membershipId(persona));
    }

    protected void setTenantStatus(UUID tenantId, String status) {
        jdbc.update("update tenants set status = ? where id = ?", status, tenantId);
    }

    /** Changes the persona's role in its tenant, e.g. {@link Persona#CASHIER_A1} to {@code KITCHEN_STAFF}. */
    protected void setMembershipRole(Persona persona, String role) {
        jdbc.update("update tenant_memberships set role = ? where id = ?", role, membershipId(persona));
    }

    protected UUID insertTenant(String name, String slug, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into tenants (id, name, slug, status, currency_code, timezone)
            values (?, ?, ?, ?, 'LKR', 'Asia/Colombo')
            """, id, name, slug, status);
        return id;
    }

    protected UUID insertRestaurant(UUID tenantId, String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into restaurants (id, tenant_id, name) values (?, ?, ?)", id, tenantId, name);
        return id;
    }

    protected UUID insertBranch(UUID tenantId, UUID restaurantId, String name, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into branches (id, tenant_id, restaurant_id, name, code, timezone)
            values (?, ?, ?, ?, ?, 'Asia/Colombo')
            """, id, tenantId, restaurantId, name, code);
        return id;
    }

    private void member(Persona persona, UUID tenantId, String role, boolean allBranches, String status,
                        UUID... branchIds) {
        membershipIds.put(persona, insertMembership(userId(persona), tenantId, role, allBranches, status, branchIds));
    }

    /** A user created in a test, with their membership id. */
    protected record Member(UUID userId, UUID membershipId, String email) {
    }

    /**
     * Creates an ACTIVE user with {@link AuthIntegrationTest#PASSWORD} and a membership, for tests that
     * need more than the seeded {@link Persona}s (e.g. a MANAGER with all branches). Log in with
     * {@code login(member.email())}.
     */
    protected Member createMember(String email, UUID tenantId, String role, boolean allBranches, String status,
                                  UUID... branchIds) {
        UUID userId = createUser(email);
        return new Member(userId, insertMembership(userId, tenantId, role, allBranches, status, branchIds), email);
    }

    protected UUID insertMembership(UUID userId, UUID tenantId, String role, boolean allBranches, String status,
                                    UUID... branchIds) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into tenant_memberships (id, tenant_id, user_id, role, all_branches, status)
            values (?, ?, ?, ?, ?, ?)
            """, id, tenantId, userId, role, allBranches, status);
        for (UUID branchId : branchIds) {
            jdbc.update("insert into branch_memberships (id, tenant_id, membership_id, branch_id) values (?, ?, ?, ?)",
                UUID.randomUUID(), tenantId, id, branchId);
        }
        return id;
    }

    // -------------------------------------------------------------- requests

    /** The persona's access token, from a real login on first use in a test. */
    protected String token(Persona persona) throws Exception {
        String token = tokens.get(persona);
        if (token == null) {
            token = login(persona.email).accessToken();
            tokens.put(persona, token);
        }
        return token;
    }

    /** Sends {@code request} with the persona's bearer token. */
    protected ResultActions perform(Persona persona, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token(persona)));
    }

    /** Sends {@code request} as JSON with the persona's bearer token. */
    protected ResultActions performJson(Persona persona, MockHttpServletRequestBuilder request, Object body)
            throws Exception {
        return perform(persona, json(request, body));
    }

    /** Gives {@code request} a JSON body, for the {@code assert…} helpers that take a request builder. */
    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, Object body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body));
    }

    // ------------------------------------------------------------ assertions

    /** An RFC 9457 problem detail with this status and {@code code} (ADR-13). */
    public static ResultMatcher problem(int status, String code) {
        return result -> {
            status().is(status).match(result);
            content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON).match(result);
            jsonPath("$.status").value(status).match(result);
            jsonPath("$.code").value(code).match(result);
        };
    }

    /**
     * Without an access token the request gets 401 {@code UNAUTHORIZED} before any tenant check (ADR-03).
     *
     * @param request builds the request for the given tenant id; called once with tenant A
     */
    protected void assertNoTokenGets401(Function<UUID, MockHttpServletRequestBuilder> request) throws Exception {
        mvc.perform(request.apply(tenantA)).andExpect(problem(401, UNAUTHORIZED));
    }

    /**
     * The OWNER of the SUSPENDED tenant gets 403 {@code TENANT_SUSPENDED} on its own tenant (BR-031).
     * For branch endpoints, build the request with {@link #suspendedBranch}.
     *
     * @param request builds the request for the given tenant id; called once with {@link #suspendedTenant}
     */
    protected void assertSuspendedTenantGets403(Function<UUID, MockHttpServletRequestBuilder> request)
            throws Exception {
        perform(Persona.SUSPENDED_TENANT_OWNER, request.apply(suspendedTenant))
            .andExpect(problem(403, TENANT_SUSPENDED));
    }

    /**
     * {@link Persona#INACTIVE_MEMBER_A} (an all-branches MANAGER whose membership is INACTIVE) gets 403
     * {@code MEMBERSHIP_INACTIVE} on tenant A (FR-008).
     *
     * @param request builds the request for the given tenant id; called once with tenant A
     */
    protected void assertInactiveMembershipGets403(Function<UUID, MockHttpServletRequestBuilder> request)
            throws Exception {
        perform(Persona.INACTIVE_MEMBER_A, request.apply(tenantA)).andExpect(problem(403, MEMBERSHIP_INACTIVE));
    }

    /**
     * Tenant B's owner calling tenant A's URL gets 404 {@code TENANT_NOT_FOUND}, with the same body as
     * a tenant id that does not exist, so tenant A's existence is not revealed (FR-007, BR-001).
     *
     * @param request builds the request for the given tenant id; called once per request sent
     */
    protected void assertOtherTenantGets404(Function<UUID, MockHttpServletRequestBuilder> request) throws Exception {
        String otherTenant = perform(Persona.OWNER_B, request.apply(tenantA))
            .andExpect(problem(404, TENANT_NOT_FOUND))
            .andReturn().getResponse().getContentAsString();
        String unknownTenant = perform(Persona.OWNER_B, request.apply(UUID.randomUUID()))
            .andExpect(problem(404, TENANT_NOT_FOUND))
            .andReturn().getResponse().getContentAsString();
        assertThat(withoutInstance(otherTenant)).isEqualTo(withoutInstance(unknownTenant));
    }

    /**
     * {@link Persona#CASHIER_A1}, and the same membership as KITCHEN_STAFF, get 403 {@code FORBIDDEN} on
     * an endpoint for OWNER and MANAGER only (SRS 2.5). The role is restored to CASHIER afterwards.
     *
     * @param request builds the request for the given tenant id; called twice with tenant A
     */
    protected void assertCashierAndKitchenStaffGet403(Function<UUID, MockHttpServletRequestBuilder> request)
            throws Exception {
        perform(Persona.CASHIER_A1, request.apply(tenantA)).andExpect(problem(403, FORBIDDEN));
        setMembershipRole(Persona.CASHIER_A1, "KITCHEN_STAFF");
        try {
            perform(Persona.CASHIER_A1, request.apply(tenantA)).andExpect(problem(403, FORBIDDEN));
        } finally {
            setMembershipRole(Persona.CASHIER_A1, "CASHIER");
        }
    }

    /**
     * {@link Persona#MANAGER_A1} (restricted to A1) gets 403 {@code BRANCH_FORBIDDEN} on branch A2 of
     * their own tenant (BR-004, FR-006).
     *
     * @param request builds the request for (tenant id, branch id)
     */
    protected void assertUnassignedBranchGets403(BiFunction<UUID, UUID, MockHttpServletRequestBuilder> request)
            throws Exception {
        perform(Persona.MANAGER_A1, request.apply(tenantA, branchA2)).andExpect(problem(403, BRANCH_FORBIDDEN));
    }

    /**
     * Tenant A's owner naming tenant B's branch under tenant A's URL gets 404 {@code BRANCH_NOT_FOUND},
     * never 403, so the branch's existence is not revealed (FR-007).
     *
     * @param request builds the request for (tenant id, branch id)
     */
    protected void assertOtherTenantsBranchGets404(BiFunction<UUID, UUID, MockHttpServletRequestBuilder> request)
            throws Exception {
        perform(Persona.OWNER_A, request.apply(tenantA, branchB1)).andExpect(problem(404, BRANCH_NOT_FOUND));
    }

    /**
     * Tenant A's owner naming tenant B's restaurant under tenant A's URL gets 404
     * {@code RESTAURANT_NOT_FOUND}, the same as an unknown restaurant id, never 403 (FR-007).
     *
     * @param request builds the request for (tenant id, restaurant id)
     */
    protected void assertOtherTenantsRestaurantGets404(BiFunction<UUID, UUID, MockHttpServletRequestBuilder> request)
            throws Exception {
        String otherTenants = perform(Persona.OWNER_A, request.apply(tenantA, restaurantB))
            .andExpect(problem(404, RESTAURANT_NOT_FOUND))
            .andReturn().getResponse().getContentAsString();
        String unknown = perform(Persona.OWNER_A, request.apply(tenantA, UUID.randomUUID()))
            .andExpect(problem(404, RESTAURANT_NOT_FOUND))
            .andReturn().getResponse().getContentAsString();
        assertThat(withoutInstance(otherTenants)).isEqualTo(withoutInstance(unknown));
    }

    /**
     * {@link Persona#MANAGER_A3} (restricted to a branch of {@link #restaurantA2}) gets 403
     * {@code RESTAURANT_FORBIDDEN} on {@link #restaurantA} of their own tenant (decision D3). Needs
     * {@link #seedsSecondRestaurant()}.
     *
     * @param request builds the request for (tenant id, restaurant id)
     */
    protected void assertOtherRestaurantsManagerGets403(BiFunction<UUID, UUID, MockHttpServletRequestBuilder> request)
            throws Exception {
        perform(Persona.MANAGER_A3, request.apply(tenantA, restaurantA)).andExpect(problem(403, RESTAURANT_FORBIDDEN));
    }

    /** The body without {@code instance}, which contains the request path and so differs per tenant id. */
    protected static JsonNode withoutInstance(String problemJson) {
        JsonNode node = JSON.readTree(problemJson);
        if (node instanceof ObjectNode object) {
            object.remove("instance");
        }
        return node;
    }
}
