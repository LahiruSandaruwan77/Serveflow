package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import lk.serveflow.shared.testsupport.TenantIsolationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * A user flagged {@code must_change_password} is held at the tenant boundary until they change it
 * (FR-071, decision D6, issue #30): every tenant route is 403 {@code PASSWORD_CHANGE_REQUIRED};
 * login, refresh, logout, {@code /me} and {@code /me/password} keep working.
 */
class ForcedPasswordChangeTest extends TenantIsolationTest {

    private static final String PASSWORD_CHANGE_REQUIRED = "PASSWORD_CHANGE_REQUIRED";
    private static final String NEW_PASSWORD = "new-horse-battery-2";

    private List<Function<UUID, MockHttpServletRequestBuilder>> tenantRoutes() {
        return List.of(
            tenant -> get("/api/v1/tenants/{t}", tenant),
            tenant -> get("/api/v1/tenants/{t}/restaurants", tenant),
            tenant -> get("/api/v1/tenants/{t}/branches", tenant),
            tenant -> get("/api/v1/tenants/{t}/branches/{b}", tenant, branchA1));
    }

    private ResultActions as(String accessToken, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    @Test
    void flaggedUserGets403OnEveryTenantRouteUntilTheyChangeIt_FR071() throws Exception {
        UUID owner = userId(Persona.OWNER_A);
        setMustChangePassword(owner, true);

        // Login still succeeds (D6): the client needs a token to change the password.
        Session session = login(Persona.OWNER_A.email);

        for (Function<UUID, MockHttpServletRequestBuilder> route : tenantRoutes()) {
            as(session.accessToken(), route.apply(tenantA)).andExpect(problem(403, PASSWORD_CHANGE_REQUIRED));
        }

        // Not tenant paths: unaffected.
        me(session.accessToken())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.mustChangePassword").value(true));
        Session refreshed = session(refresh(session.refreshToken()).andExpect(status().isOk()).andReturn());

        changePassword(session.accessToken(), PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

        // The same access token now works: the flag is read from the database on every request (ADR-03).
        for (Function<UUID, MockHttpServletRequestBuilder> route : tenantRoutes()) {
            as(session.accessToken(), route.apply(tenantA)).andExpect(status().isOk());
        }
        me(session.accessToken()).andExpect(jsonPath("$.mustChangePassword").value(false));
        assertThat(mustChangePassword(owner)).isFalse();
        // The password change ended the earlier session.
        refresh(refreshed.refreshToken()).andExpect(problem(401, "INVALID_REFRESH_TOKEN"));
    }

    @Test
    void logoutStillWorks() throws Exception {
        setMustChangePassword(userId(Persona.OWNER_A), true);
        Session session = login(Persona.OWNER_A.email);

        logout(session.refreshToken()).andExpect(status().isNoContent());
        refresh(session.refreshToken()).andExpect(problem(401, "INVALID_REFRESH_TOKEN"));
    }

    @Test
    void settingTheFlagTakesEffectOnTheNextRequest() throws Exception {
        perform(Persona.MANAGER_A1, get("/api/v1/tenants/{t}/branches", tenantA)).andExpect(status().isOk());

        setMustChangePassword(userId(Persona.MANAGER_A1), true);

        perform(Persona.MANAGER_A1, get("/api/v1/tenants/{t}/branches", tenantA))
            .andExpect(problem(403, PASSWORD_CHANGE_REQUIRED));
    }

    @Test
    void nonMemberWithTheFlagStillGets404_FR007() throws Exception {
        setMustChangePassword(userId(Persona.NO_MEMBERSHIP), true);
        setMustChangePassword(userId(Persona.OWNER_B), true);

        perform(Persona.NO_MEMBERSHIP, get("/api/v1/tenants/{t}", tenantA)).andExpect(problem(404, TENANT_NOT_FOUND));
        // Another tenant's member learns nothing about tenant A either.
        assertOtherTenantGets404(tenant -> get("/api/v1/tenants/{t}", tenant));
    }

    @Test
    void inactiveUserComesBeforeTheFlag() throws Exception {
        UUID cashier = userId(Persona.CASHIER_A1);
        String token = token(Persona.CASHIER_A1);
        setMustChangePassword(cashier, true);
        setUserStatus(cashier, "INACTIVE");

        as(token, get("/api/v1/tenants/{t}/branches", tenantA)).andExpect(problem(403, "ACCOUNT_INACTIVE"));
    }

    @Test
    void theFlagComesBeforeInactiveMembershipAndSuspension() throws Exception {
        setMustChangePassword(userId(Persona.INACTIVE_MEMBER_A), true);
        setMustChangePassword(userId(Persona.SUSPENDED_TENANT_OWNER), true);

        perform(Persona.INACTIVE_MEMBER_A, get("/api/v1/tenants/{t}/branches", tenantA))
            .andExpect(problem(403, PASSWORD_CHANGE_REQUIRED));
        perform(Persona.SUSPENDED_TENANT_OWNER, get("/api/v1/tenants/{t}/branches", suspendedTenant))
            .andExpect(problem(403, PASSWORD_CHANGE_REQUIRED));
    }

    @Test
    void noTokenIsStill401() throws Exception {
        setMustChangePassword(userId(Persona.OWNER_A), true);

        assertNoTokenGets401(tenant -> get("/api/v1/tenants/{t}", tenant));
    }
}
