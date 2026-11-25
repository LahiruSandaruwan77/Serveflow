package lk.serveflow.identity.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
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

/** {@code POST /api/v1/auth/login} (FR-001, FR-003, FR-008, FR-068, NFR-006, NFR-029, ADR-03, issue #15). */
class AuthLoginTest extends AuthIntegrationTest {

    private static final String EMAIL = "nimal@example.lk";

    @Autowired
    LoginThrottle throttle;

    @BeforeEach
    void clearThrottle() {
        throttle.clear();
    }

    // ---------------------------------------------------------------- success

    @Test
    void returnsAccessTokenBodyAndRefreshCookie_FR001() throws Exception {
        createUser(EMAIL);

        MvcResult result = loginRequest("  Nimal@Example.LK ", PASSWORD)
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$", aMapWithSize(3)))
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(900))
            .andExpect(jsonPath("$.accessToken").isString())
            .andReturn();
        Session session = session(result);

        // ADR-03 cookie attributes
        assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).hasSize(1);
        assertThat(session.setCookie())
            .startsWith(COOKIE + "=")
            .contains("; Path=/api/v1/auth")
            .contains("; Max-Age=1209600")
            .contains("; Secure")
            .contains("; HttpOnly")
            .contains("; SameSite=Strict");
        assertThat(session.refreshToken()).matches("[A-Za-z0-9_-]{43}");
    }

    @Test
    void accessTokenHasOnlySubIssIatExpJti_ADR03() throws Exception {
        UUID userId = createUser(EMAIL);
        Instant now = clock.instant();

        Map<String, Object> claims = jwtClaims(login(EMAIL).accessToken());

        // No roles, tenant ids or email in the token.
        assertThat(claims).containsOnlyKeys("sub", "iss", "iat", "exp", "jti");
        assertThat(claims.get("sub")).isEqualTo(userId.toString());
        assertThat(claims.get("iss")).isEqualTo("serveflow");
        long iat = ((Number) claims.get("iat")).longValue();
        long exp = ((Number) claims.get("exp")).longValue();
        assertThat(iat).isEqualTo(now.getEpochSecond());
        assertThat(exp - iat).isEqualTo(Duration.ofMinutes(15).toSeconds());
        assertThat(UUID.fromString((String) claims.get("jti"))).isNotNull();
        assertThat(claims.values()).noneMatch(v -> String.valueOf(v).contains(EMAIL));
    }

    @Test
    void eachLoginGetsADistinctJti() throws Exception {
        createUser(EMAIL);
        assertThat(jwtClaims(login(EMAIL).accessToken()).get("jti"))
            .isNotEqualTo(jwtClaims(login(EMAIL).accessToken()).get("jti"));
    }

    @Test
    void storesOnlyTheHashOfTheRefreshTokenWithA14DayExpiry_NFR006() throws Exception {
        UUID userId = createUser(EMAIL);
        Instant now = clock.instant();

        Session session = login(EMAIL);

        Map<String, Object> row = jdbc.queryForMap("select * from refresh_tokens where user_id = ?", userId);
        assertThat((String) row.get("token_hash")).hasSize(64).isNotEqualTo(session.refreshToken());
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where token_hash = ?",
            Integer.class, session.refreshToken())).isZero();
        assertThat(row.get("revoked_at")).isNull();
        assertThat(row.get("user_agent")).isEqualTo("JUnit");
        assertThat(((Timestamp) row.get("expires_at")).toInstant())
            .isCloseTo(now.plus(Duration.ofDays(14)), within(1, ChronoUnit.MILLIS));
    }

    @Test
    void updatesLastLoginAtAndAuditsSuccess_FR068() throws Exception {
        UUID userId = createUser(EMAIL);
        Instant now = clock.instant();

        login(EMAIL);

        Timestamp lastLogin = jdbc.queryForObject("select last_login_at from users where id = ?", Timestamp.class, userId);
        assertThat(lastLogin.toInstant()).isCloseTo(now, within(1, ChronoUnit.MILLIS));

        Map<String, Object> audit = jdbc.queryForMap("select * from audit_logs");
        assertThat(audit.get("action")).isEqualTo("LOGIN_SUCCEEDED");
        assertThat(audit.get("actor_user_id")).isEqualTo(userId);
        assertThat(audit.get("tenant_id")).isNull();
        assertThat(audit.get("entity_type")).isEqualTo("USER");
        assertThat(audit.get("entity_id")).isEqualTo(userId);
        assertThat(JSON.readTree(audit.get("details").toString()).get("email").asString()).isEqualTo(EMAIL);
    }

    @Test
    void ignoresAStaleAuthorizationHeader() throws Exception {
        createUser(EMAIL);
        mvc.perform(post(LOGIN)
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-valid-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
            .andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- failure

    @Test
    void unknownEmailAndWrongPasswordGetIdenticalResponses_FR003() throws Exception {
        UUID userId = createUser(EMAIL);

        MvcResult unknown = loginRequest("nobody@example.lk", PASSWORD)
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
            .andReturn();
        MvcResult wrong = loginRequest(EMAIL, "wrong-password-1")
            .andExpect(status().isUnauthorized())
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
            .andReturn();

        assertThat(wrong.getResponse().getContentAsString()).isEqualTo(unknown.getResponse().getContentAsString());

        List<Map<String, Object>> audits = jdbc.queryForList(
            "select actor_user_id, details::text as details from audit_logs where action = 'LOGIN_FAILED'");
        assertThat(audits).hasSize(2);
        assertThat(audits).anySatisfy(a -> {
            assertThat(a.get("actor_user_id")).isNull();
            assertThat(a.get("details").toString()).contains("nobody@example.lk").contains("UNKNOWN_EMAIL");
        });
        assertThat(audits).anySatisfy(a -> {
            assertThat(a.get("actor_user_id")).isEqualTo(userId);
            assertThat(a.get("details").toString()).contains(EMAIL).contains("WRONG_PASSWORD");
        });
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens", Integer.class)).isZero();
    }

    @Test
    void inactiveUserWithCorrectPasswordGets403_FR008() throws Exception {
        UUID userId = createUser(EMAIL, "INACTIVE");

        loginRequest(EMAIL, PASSWORD)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"))
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        Map<String, Object> audit = jdbc.queryForMap("select actor_user_id, action, details::text as details from audit_logs");
        assertThat(audit.get("action")).isEqualTo("LOGIN_FAILED");
        assertThat(audit.get("actor_user_id")).isEqualTo(userId);
        assertThat(audit.get("details").toString()).contains("ACCOUNT_INACTIVE");
        assertThat(jdbc.queryForObject("select last_login_at from users where id = ?", Timestamp.class, userId)).isNull();
    }

    @Test
    void inactiveUserWithWrongPasswordGetsInvalidCredentials() throws Exception {
        createUser(EMAIL, "INACTIVE");

        loginRequest(EMAIL, "wrong-password-1")
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void invalidBodyIsRejectedWithoutEchoingThePassword_NFR007() throws Exception {
        String body = loginRequest("not-an-email", "secret-password-value")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.email").exists())
            .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("secret-password-value");

        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"x\",\"remember\":true}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.remember").value("is not a known field"));

        mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + EMAIL + "\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.password").exists());
    }

    // --------------------------------------------------------------- throttle

    @Test
    void fiveFailuresLockTheEmailFor15MinutesEvenForTheRightPassword_NFR029() throws Exception {
        createUser(EMAIL);
        for (int i = 0; i < 5; i++) {
            loginRequest(EMAIL, "wrong-password-" + i).andExpect(status().isUnauthorized());
        }

        loginRequest(EMAIL, PASSWORD)
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"))
            .andExpect(header().string(HttpHeaders.RETRY_AFTER, "900"))
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        clock.advance(Duration.ofMinutes(10));
        loginRequest(EMAIL, PASSWORD)
            .andExpect(status().isTooManyRequests())
            .andExpect(header().string(HttpHeaders.RETRY_AFTER, "300"));

        clock.advance(Duration.ofMinutes(5));
        loginRequest(EMAIL, PASSWORD).andExpect(status().isOk());

        // Only the five real failures are audited, not the refused attempts.
        assertThat(jdbc.queryForObject("select count(*) from audit_logs where action = 'LOGIN_FAILED'", Integer.class))
            .isEqualTo(5);
    }

    @Test
    void throttleCountsByNormalisedEmail() throws Exception {
        createUser(EMAIL);
        for (String variant : List.of("NIMAL@example.lk", " nimal@EXAMPLE.lk", "Nimal@Example.Lk", EMAIL, "nimal@example.LK ")) {
            loginRequest(variant, "wrong-password-1").andExpect(status().isUnauthorized());
        }
        loginRequest(EMAIL, PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void unknownEmailsAreThrottledToo() throws Exception {
        for (int i = 0; i < 5; i++) {
            loginRequest("nobody@example.lk", PASSWORD).andExpect(status().isUnauthorized());
        }
        loginRequest("nobody@example.lk", PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void failuresOlderThan15MinutesDoNotCount() throws Exception {
        createUser(EMAIL);
        for (int i = 0; i < 4; i++) {
            loginRequest(EMAIL, "wrong-password-1").andExpect(status().isUnauthorized());
        }
        clock.advance(Duration.ofMinutes(16));
        loginRequest(EMAIL, "wrong-password-1").andExpect(status().isUnauthorized());
        loginRequest(EMAIL, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void successfulLoginResetsTheFailureCount() throws Exception {
        createUser(EMAIL);
        for (int i = 0; i < 4; i++) {
            loginRequest(EMAIL, "wrong-password-1").andExpect(status().isUnauthorized());
        }
        loginRequest(EMAIL, PASSWORD).andExpect(status().isOk());
        for (int i = 0; i < 4; i++) {
            loginRequest(EMAIL, "wrong-password-1").andExpect(status().isUnauthorized());
        }
        loginRequest(EMAIL, PASSWORD).andExpect(status().isOk());
    }
}
