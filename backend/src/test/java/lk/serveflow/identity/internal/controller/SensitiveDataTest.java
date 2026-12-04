package lk.serveflow.identity.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lk.serveflow.AuthIntegrationTest;
import lk.serveflow.identity.api.IssuedResetLink;
import lk.serveflow.identity.api.PasswordResetService;
import lk.serveflow.identity.internal.service.LoginThrottle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MvcResult;

/**
 * No response, log line or audit row contains the password, a raw refresh token, the password hash
 * or a token hash (NFR-008, FR-068, issues #15 and #30). Runs every auth flow, including the failure
 * paths.
 */
@ExtendWith(OutputCaptureExtension.class)
class SensitiveDataTest extends AuthIntegrationTest {

    private static final String EMAIL = "nimal@example.lk";
    private static final String WRONG_PASSWORD = "wrong-password-7f3a";
    private static final String CHANGED_PASSWORD = "changed-password-9c2e";
    private static final String RESET_PASSWORD = "reset-password-4b1d";
    private static final String SHORT_PASSWORD = "short-7";

    @Autowired
    LoginThrottle throttle;

    @Autowired
    PasswordResetService resets;

    @BeforeEach
    void clearThrottle() {
        throttle.clear();
    }

    @Test
    void secretsNeverLeak_NFR008(CapturedOutput output) throws Exception {
        UUID userId = createUser(EMAIL);
        List<MockHttpServletResponse> responses = new ArrayList<>();
        List<String> rawRefreshTokens = new ArrayList<>();

        // login: success, wrong password, unknown email, invalid body, then lockout
        MvcResult loggedIn = loginRequest(EMAIL, PASSWORD).andExpect(status().isOk()).andReturn();
        responses.add(loggedIn.getResponse());
        Session session = session(loggedIn);
        rawRefreshTokens.add(session.refreshToken());
        responses.add(loginRequest(EMAIL, WRONG_PASSWORD).andReturn().getResponse());
        responses.add(loginRequest("nobody@example.lk", WRONG_PASSWORD).andReturn().getResponse());
        responses.add(loginRequest("not-an-email", WRONG_PASSWORD).andReturn().getResponse());

        // refresh, reuse (family revoked, WARN logged), /me, logout
        MvcResult rotated = refresh(session.refreshToken()).andExpect(status().isOk()).andReturn();
        responses.add(rotated.getResponse());
        Session second = session(rotated);
        rawRefreshTokens.add(second.refreshToken());
        responses.add(refresh(session.refreshToken()).andExpect(status().isUnauthorized()).andReturn().getResponse());

        Session third = login(EMAIL);
        rawRefreshTokens.add(third.refreshToken());
        responses.add(me(third.accessToken()).andExpect(status().isOk()).andReturn().getResponse());
        responses.add(logout(third.refreshToken()).andReturn().getResponse());

        setUserStatus(userId, "INACTIVE");
        responses.add(loginRequest(EMAIL, PASSWORD).andReturn().getResponse());

        for (int i = 0; i < 5; i++) {
            responses.add(loginRequest("locked@example.lk", WRONG_PASSWORD).andReturn().getResponse());
        }
        responses.add(loginRequest("locked@example.lk", WRONG_PASSWORD).andExpect(status().isTooManyRequests())
            .andReturn().getResponse());

        List<String> secrets = new ArrayList<>(List.of(PASSWORD, WRONG_PASSWORD, passwordHash()));
        secrets.addAll(rawRefreshTokens);
        secrets.addAll(jdbc.queryForList("select token_hash from refresh_tokens", String.class));
        assertThat(secrets).hasSizeGreaterThanOrEqualTo(3 + 3 + 3);

        // Responses: bodies and every header except the Set-Cookie that delivers a new token.
        for (MockHttpServletResponse response : responses) {
            String body = response.getContentAsString();
            for (String secret : secrets) {
                assertThat(body).doesNotContain(secret);
            }
            for (String name : response.getHeaderNames()) {
                if (name.equalsIgnoreCase(HttpHeaders.SET_COOKIE)) {
                    continue;
                }
                for (String value : response.getHeaders(name)) {
                    for (String secret : secrets) {
                        assertThat(value).as("header %s", name).doesNotContain(secret);
                    }
                }
            }
        }

        // Audit rows (several LOGIN_SUCCEEDED / LOGIN_FAILED were written).
        List<String> auditRows = jdbc.queryForList(
            "select action || ' ' || coalesce(entity_type, '') || ' ' || details::text from audit_logs", String.class);
        assertThat(auditRows).hasSizeGreaterThanOrEqualTo(8);
        for (String row : auditRows) {
            for (String secret : secrets) {
                assertThat(row).doesNotContain(secret);
            }
        }

        // Logs, including the refresh-reuse and lockout warnings.
        assertThat(output.getAll()).contains("Revoked refresh token reused").contains("Login locked");
        for (String secret : secrets) {
            assertThat(output.getAll()).doesNotContain(secret);
        }
    }

    /** Password change and reset links (issue #30), every success and failure path. */
    @Test
    void passwordChangeAndResetNeverLeakSecrets_NFR008(CapturedOutput output) throws Exception {
        UUID userId = createUser(EMAIL);
        UUID ownerId = createUser("owner@example.lk");
        UUID tenantId = UUID.randomUUID();
        jdbc.update("insert into tenants (id, name, slug) values (?, 'Perera Foods', 'perera-foods')", tenantId);
        List<MockHttpServletResponse> responses = new ArrayList<>();
        List<String> secrets = new ArrayList<>(List.of(PASSWORD, WRONG_PASSWORD, CHANGED_PASSWORD, RESET_PASSWORD,
            SHORT_PASSWORD, passwordHash()));

        // change: success, wrong current, unchanged, invalid body, no token, then lockout
        Session session = login(EMAIL);
        secrets.add(session.refreshToken());
        MvcResult changed = changePassword(session.accessToken(), PASSWORD, CHANGED_PASSWORD)
            .andExpect(status().isOk()).andReturn();
        responses.add(changed.getResponse());
        Session afterChange = session(changed);
        secrets.add(afterChange.refreshToken());
        secrets.add(storedPasswordHash(userId));
        responses.add(changePassword(session.accessToken(), CHANGED_PASSWORD, CHANGED_PASSWORD)
            .andExpect(status().isUnprocessableContent()).andReturn().getResponse());
        responses.add(changePassword(session.accessToken(), CHANGED_PASSWORD, SHORT_PASSWORD)
            .andExpect(status().isBadRequest()).andReturn().getResponse());
        responses.add(changePassword(null, CHANGED_PASSWORD, RESET_PASSWORD)
            .andExpect(status().isUnauthorized()).andReturn().getResponse());
        for (int i = 0; i < 5; i++) {
            responses.add(changePassword(session.accessToken(), WRONG_PASSWORD, RESET_PASSWORD)
                .andExpect(status().isUnprocessableContent()).andReturn().getResponse());
        }
        responses.add(changePassword(session.accessToken(), CHANGED_PASSWORD, RESET_PASSWORD)
            .andExpect(status().isTooManyRequests()).andReturn().getResponse());

        // reset: issue, invalid body, success, reuse, revoked, malformed, inactive user
        IssuedResetLink revoked = resets.issue(tenantId, ownerId, userId, null);
        IssuedResetLink link = resets.issue(tenantId, ownerId, userId, null);
        secrets.addAll(List.of(revoked.rawToken(), link.rawToken()));
        responses.add(resetPassword(link.rawToken(), SHORT_PASSWORD).andExpect(status().isBadRequest())
            .andReturn().getResponse());
        responses.add(resetPassword(link.rawToken(), RESET_PASSWORD).andExpect(status().isNoContent())
            .andReturn().getResponse());
        secrets.add(storedPasswordHash(userId));
        responses.add(resetPassword(link.rawToken(), RESET_PASSWORD).andExpect(status().isGone())
            .andReturn().getResponse());
        responses.add(resetPassword(revoked.rawToken(), RESET_PASSWORD).andExpect(status().isGone())
            .andReturn().getResponse());
        responses.add(resetPassword("not-a-token", RESET_PASSWORD).andExpect(status().isGone())
            .andReturn().getResponse());
        IssuedResetLink inactive = resets.issue(tenantId, ownerId, userId, null);
        secrets.add(inactive.rawToken());
        setUserStatus(userId, "INACTIVE");
        responses.add(resetPassword(inactive.rawToken(), RESET_PASSWORD).andExpect(status().isGone())
            .andReturn().getResponse());

        secrets.addAll(jdbc.queryForList("select token_hash from refresh_tokens", String.class));
        secrets.addAll(jdbc.queryForList("select token_hash from password_reset_tokens", String.class));
        assertThat(secrets).hasSizeGreaterThanOrEqualTo(6 + 2 + 2 + 3 + 2 + 3);

        for (MockHttpServletResponse response : responses) {
            String body = response.getContentAsString();
            for (String secret : secrets) {
                assertThat(body).doesNotContain(secret);
            }
            for (String name : response.getHeaderNames()) {
                if (name.equalsIgnoreCase(HttpHeaders.SET_COOKIE)) {
                    continue;
                }
                for (String value : response.getHeaders(name)) {
                    for (String secret : secrets) {
                        assertThat(value).as("header %s", name).doesNotContain(secret);
                    }
                }
            }
        }

        List<String> auditRows = jdbc.queryForList(
            "select action || ' ' || coalesce(entity_type, '') || ' ' || details::text from audit_logs", String.class);
        assertThat(auditRows).anyMatch(r -> r.startsWith("PASSWORD_CHANGED"))
            .anyMatch(r -> r.startsWith("PASSWORD_RESET_ISSUED"))
            .anyMatch(r -> r.startsWith("PASSWORD_RESET_COMPLETED"));
        for (String row : auditRows) {
            for (String secret : secrets) {
                assertThat(row).doesNotContain(secret);
            }
        }

        // Logs, including the password-change lockout warning (logged by the shared throttle).
        assertThat(output.getAll()).contains("Login locked");
        for (String secret : secrets) {
            assertThat(output.getAll()).doesNotContain(secret);
        }
    }
}
