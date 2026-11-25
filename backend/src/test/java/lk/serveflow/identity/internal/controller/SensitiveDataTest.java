package lk.serveflow.identity.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lk.serveflow.AuthIntegrationTest;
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
 * or a token hash (NFR-008, FR-068, issue #15). Runs every auth flow, including the failure paths.
 */
@ExtendWith(OutputCaptureExtension.class)
class SensitiveDataTest extends AuthIntegrationTest {

    private static final String EMAIL = "nimal@example.lk";
    private static final String WRONG_PASSWORD = "wrong-password-7f3a";

    @Autowired
    LoginThrottle throttle;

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
}
