package lk.serveflow.identity.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.AuthIntegrationTest;
import lk.serveflow.identity.internal.service.LoginThrottle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** {@code POST /api/v1/me/password} (FR-071, FR-068, NFR-002, NFR-006, ADR-03, issue #30). */
class PasswordChangeTest extends AuthIntegrationTest {

    private static final String EMAIL = "nimal@example.lk";
    private static final String NEW_PASSWORD = "new-horse-battery-2";

    @Autowired
    LoginThrottle throttle;

    @BeforeEach
    void clearThrottle() {
        throttle.clear();
    }

    private int auditCount(String action) {
        return jdbc.queryForObject("select count(*) from audit_logs where action = ?", Integer.class, action);
    }

    // ---------------------------------------------------------------- success

    @Test
    void returnsANewSessionAndEndsEveryOtherOne_FR071_ADR03() throws Exception {
        UUID userId = createUser(EMAIL);
        Session thisDevice = login(EMAIL);
        Session otherDevice = login(EMAIL);
        setMustChangePassword(userId, true);

        MvcResult result = changePassword(thisDevice.accessToken(), PASSWORD, NEW_PASSWORD)
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$", aMapWithSize(3)))
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(900))
            .andExpect(jsonPath("$.accessToken").isString())
            .andReturn();
        Session changed = session(result);

        // Same cookie as login (ADR-03).
        assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).hasSize(1);
        assertThat(changed.setCookie())
            .startsWith(COOKIE + "=")
            .contains("; Path=/api/v1/auth").contains("; Max-Age=1209600")
            .contains("; Secure").contains("; HttpOnly").contains("; SameSite=Strict");
        assertThat(changed.refreshToken()).matches("[A-Za-z0-9_-]{43}")
            .isNotEqualTo(thisDevice.refreshToken()).isNotEqualTo(otherDevice.refreshToken());
        assertThat(jwtClaims(changed.accessToken()).get("sub")).isEqualTo(userId.toString());
        me(changed.accessToken()).andExpect(status().isOk());

        // The new session is the only one left: a new family, every older family revoked.
        refresh(thisDevice.refreshToken())
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
        refresh(otherDevice.refreshToken())
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
        refresh(changed.refreshToken()).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(distinct family_id) from refresh_tokens", Integer.class))
            .isEqualTo(3);

        // NFR-002: stored as a new BCrypt hash of the new password; the flag is cleared.
        String hash = storedPasswordHash(userId);
        assertThat(hash).isNotEqualTo(passwordHash()).startsWith("$2a$12$");
        assertThat(passwordMatches(NEW_PASSWORD, hash)).isTrue();
        assertThat(passwordMatches(PASSWORD, hash)).isFalse();
        assertThat(mustChangePassword(userId)).isFalse();

        // Login uses the new password.
        loginRequest(EMAIL, PASSWORD).andExpect(status().isUnauthorized());
        loginRequest(EMAIL, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void auditsPasswordChanged_FR068() throws Exception {
        UUID userId = createUser(EMAIL);
        Session session = login(EMAIL);

        changePassword(session.accessToken(), PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

        Map<String, Object> audit = jdbc.queryForMap("""
            select actor_user_id, tenant_id, entity_type, entity_id, ip_address::text as ip, details::text as details
            from audit_logs where action = 'PASSWORD_CHANGED'
            """);
        assertThat(audit.get("actor_user_id")).isEqualTo(userId);
        assertThat(audit.get("tenant_id")).isNull();
        assertThat(audit.get("entity_type")).isEqualTo("USER");
        assertThat(audit.get("entity_id")).isEqualTo(userId);
        assertThat(audit.get("ip")).isNotNull();
        assertThat(audit.get("details").toString())
            .doesNotContain(PASSWORD).doesNotContain(NEW_PASSWORD).doesNotContain(storedPasswordHash(userId));
    }

    @Test
    void theOldAccessTokenStaysValidUntilItExpires_ADR03() throws Exception {
        createUser(EMAIL);
        Session session = login(EMAIL);

        changePassword(session.accessToken(), PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

        // Access tokens are stateless and live 15 minutes (NFR-006); refresh tokens are what is revoked.
        me(session.accessToken()).andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- failure

    @Test
    void wrongCurrentPasswordIs422AndChangesNothing() throws Exception {
        UUID userId = createUser(EMAIL);
        Session session = login(EMAIL);

        changePassword(session.accessToken(), "wrong-password-1", NEW_PASSWORD)
            .andExpect(status().isUnprocessableContent())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("CURRENT_PASSWORD_INCORRECT"))
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        assertThat(storedPasswordHash(userId)).isEqualTo(passwordHash());
        assertThat(auditCount("PASSWORD_CHANGED")).isZero();
        refresh(session.refreshToken()).andExpect(status().isOk());
    }

    @Test
    void newPasswordEqualToTheCurrentOneIs422() throws Exception {
        UUID userId = createUser(EMAIL);
        Session session = login(EMAIL);

        changePassword(session.accessToken(), PASSWORD, PASSWORD)
            .andExpect(status().isUnprocessableContent())
            .andExpect(jsonPath("$.code").value("PASSWORD_UNCHANGED"))
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        assertThat(storedPasswordHash(userId)).isEqualTo(passwordHash());
        assertThat(auditCount("PASSWORD_CHANGED")).isZero();
        refresh(session.refreshToken()).andExpect(status().isOk());
    }

    @Test
    void invalidBodiesAre400WithFieldErrors_NFR002_NFR007() throws Exception {
        UUID userId = createUser(EMAIL);
        String token = login(EMAIL).accessToken();

        changePassword(token, PASSWORD, "short-7")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.newPassword").value("must be at least 8 characters"));
        // 37 characters but 74 UTF-8 bytes: BCrypt would silently ignore the rest.
        changePassword(token, PASSWORD, "é".repeat(37))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.newPassword").exists());
        changePassword(token, "", NEW_PASSWORD)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.currentPassword").exists());
        changePassword(token, PASSWORD, null)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.newPassword").exists());
        mvc.perform(post(ME_PASSWORD).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"" + NEW_PASSWORD
                    + "\",\"confirm\":\"x\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.confirm").value("is not a known field"));

        assertThat(storedPasswordHash(userId)).isEqualTo(passwordHash());
        assertThat(auditCount("PASSWORD_CHANGED")).isZero();
    }

    @Test
    void validationErrorsNeverEchoThePasswords_NFR008() throws Exception {
        createUser(EMAIL);
        String token = login(EMAIL).accessToken();

        String body = changePassword(token, "current-secret-value", "short-7")
            .andExpect(status().isBadRequest())
            .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("current-secret-value").doesNotContain("short-7");
    }

    @Test
    void noAccessTokenIs401() throws Exception {
        createUser(EMAIL);

        changePassword(null, PASSWORD, NEW_PASSWORD)
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        changePassword("not-a-jwt", PASSWORD, NEW_PASSWORD)
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void inactiveUserIs403_FR008() throws Exception {
        UUID userId = createUser(EMAIL);
        String token = login(EMAIL).accessToken();
        setUserStatus(userId, "INACTIVE");

        changePassword(token, PASSWORD, NEW_PASSWORD)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"))
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        assertThat(storedPasswordHash(userId)).isEqualTo(passwordHash());
    }

    // --------------------------------------------------------------- throttle

    @Test
    void fiveWrongCurrentPasswordsBlockChangesFor15Minutes_NFR029() throws Exception {
        createUser(EMAIL);
        String token = login(EMAIL).accessToken();
        for (int i = 0; i < 5; i++) {
            changePassword(token, "wrong-password-" + i, NEW_PASSWORD).andExpect(status().isUnprocessableContent());
        }

        // Refused even with the right current password, before it is checked.
        changePassword(token, PASSWORD, NEW_PASSWORD)
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"))
            .andExpect(jsonPath("$.detail").value("Too many incorrect current passwords. Try again later."))
            .andExpect(header().string(HttpHeaders.RETRY_AFTER, "900"))
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        // A wrong current password is not a failed login: logging in still works.
        String fresh = login(EMAIL).accessToken();

        clock.advance(Duration.ofMinutes(15));
        changePassword(fresh, PASSWORD, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void failedLoginsDoNotBlockAPasswordChange() throws Exception {
        createUser(EMAIL);
        String token = login(EMAIL).accessToken();
        for (int i = 0; i < 5; i++) {
            loginRequest(EMAIL, "wrong-password-" + i).andExpect(status().isUnauthorized());
        }
        loginRequest(EMAIL, PASSWORD).andExpect(status().isTooManyRequests());

        changePassword(token, PASSWORD, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void theLimitIsPerUser() throws Exception {
        createUser(EMAIL);
        createUser("kamala@example.lk");
        String nimal = login(EMAIL).accessToken();
        String kamala = login("kamala@example.lk").accessToken();
        for (int i = 0; i < 5; i++) {
            changePassword(nimal, "wrong-password-1", NEW_PASSWORD).andExpect(status().isUnprocessableContent());
        }

        changePassword(kamala, PASSWORD, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void aSuccessfulChangeResetsTheCount() throws Exception {
        createUser(EMAIL);
        String token = login(EMAIL).accessToken();
        for (int i = 0; i < 4; i++) {
            changePassword(token, "wrong-password-1", NEW_PASSWORD).andExpect(status().isUnprocessableContent());
        }
        changePassword(token, PASSWORD, NEW_PASSWORD).andExpect(status().isOk());
        for (int i = 0; i < 4; i++) {
            changePassword(token, "wrong-password-1", PASSWORD).andExpect(status().isUnprocessableContent());
        }

        changePassword(token, NEW_PASSWORD, "third-password-3").andExpect(status().isOk());
        assertThat(auditCount("PASSWORD_CHANGED")).isEqualTo(2);
        // Wrong current passwords are not failed logins.
        assertThat(auditCount("LOGIN_FAILED")).isZero();
    }
}
