package lk.serveflow.identity.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import lk.serveflow.AuthIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MvcResult;

/** {@code POST /api/v1/auth/refresh}: rotation and theft detection (FR-069, NFR-006, ADR-03, issue #15). */
class AuthRefreshTest extends AuthIntegrationTest {

    private static final String EMAIL = "nimal@example.lk";

    @Test
    void rotatesTheTokenWithinTheSameFamily_FR069() throws Exception {
        UUID userId = createUser(EMAIL);
        Session first = login(EMAIL);

        MvcResult result = refresh(first.refreshToken())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", aMapWithSize(3)))
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(900))
            .andReturn();
        Session second = session(result);

        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThat(second.setCookie())
            .contains("; Path=/api/v1/auth").contains("; Max-Age=1209600")
            .contains("; Secure").contains("; HttpOnly").contains("; SameSite=Strict");
        assertThat(jwtClaims(second.accessToken()).get("sub")).isEqualTo(userId.toString());
        me(second.accessToken()).andExpect(status().isOk());

        // Old token revoked, new one active, both in one family.
        assertThat(jdbc.queryForObject("select count(distinct family_id) from refresh_tokens", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where revoked_at is null", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens", Integer.class)).isEqualTo(2);

        // The new cookie keeps working.
        Session third = session(refresh(second.refreshToken()).andExpect(status().isOk()).andReturn());
        assertThat(third.refreshToken()).isNotEqualTo(second.refreshToken());
    }

    @Test
    void reusingARotatedTokenRevokesTheWholeFamily_FR069() throws Exception {
        UUID userId = createUser(EMAIL);
        Session original = login(EMAIL);
        Session rotated = session(refresh(original.refreshToken()).andExpect(status().isOk()).andReturn());
        Session otherDevice = login(EMAIL);   // a separate family, which must survive

        refresh(original.refreshToken())
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"))
            .andExpect(refreshCookieCleared());

        // The thief's (or victim's) newer token is dead too.
        refresh(rotated.refreshToken())
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        refresh(otherDevice.refreshToken()).andExpect(status().isOk());

        // FR-068: each presentation of a revoked token is audited with the family id, never the
        // token or its hash. Two here: the reused original, then the rotated token it killed.
        UUID familyId = jdbc.queryForObject("select family_id from refresh_tokens where token_hash = ?",
            UUID.class, sha256Hex(original.refreshToken()));
        List<Map<String, Object>> audits = jdbc.queryForList("""
            select actor_user_id, tenant_id, entity_type, entity_id, ip_address::text as ip, details::text as details
            from audit_logs where action = 'REFRESH_TOKEN_REUSE_DETECTED'
            """);
        assertThat(audits).hasSize(2);
        for (Map<String, Object> audit : audits) {
            assertThat(audit.get("actor_user_id")).isEqualTo(userId);
            assertThat(audit.get("tenant_id")).isNull();
            assertThat(audit.get("entity_type")).isEqualTo("USER");
            assertThat(audit.get("entity_id")).isEqualTo(userId);
            assertThat(audit.get("ip")).isNotNull();
            assertThat(JSON.readTree(audit.get("details").toString()).get("familyId").asString())
                .isEqualTo(familyId.toString());
            for (String secret : List.of(original.refreshToken(), sha256Hex(original.refreshToken()),
                    rotated.refreshToken(), sha256Hex(rotated.refreshToken()))) {
                assertThat(audit.get("details").toString()).doesNotContain(secret);
            }
        }
    }

    @Test
    void reuseIsAuditedOncePerReusedPresentation() throws Exception {
        createUser(EMAIL);
        Session original = login(EMAIL);
        refresh(original.refreshToken()).andExpect(status().isOk());

        refresh(original.refreshToken()).andExpect(status().isUnauthorized());
        // An unknown or expired token is not reuse.
        refresh("A".repeat(43)).andExpect(status().isUnauthorized());

        assertThat(jdbc.queryForObject(
            "select count(*) from audit_logs where action = 'REFRESH_TOKEN_REUSE_DETECTED'", Integer.class)).isEqualTo(1);
    }

    @Test
    void expiredTokenIsRejected_NFR006() throws Exception {
        createUser(EMAIL);
        Session session = login(EMAIL);

        clock.advance(Duration.ofDays(14).minusSeconds(1));
        Session renewed = session(refresh(session.refreshToken()).andExpect(status().isOk()).andReturn());

        clock.advance(Duration.ofDays(14).plusSeconds(1));
        refresh(renewed.refreshToken())
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void missingUnknownOrMalformedCookieIsRejected() throws Exception {
        refresh(null)
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
        refresh("A".repeat(43))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
        refresh("not a token")
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void inactiveUserGets403AndTheFamilyIsRevoked_FR008() throws Exception {
        UUID userId = createUser(EMAIL);
        Session session = login(EMAIL);
        setUserStatus(userId, "INACTIVE");

        refresh(session.refreshToken())
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"))
            .andExpect(refreshCookieCleared());
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where revoked_at is null", Integer.class)).isZero();

        // Reactivating does not bring the session back.
        setUserStatus(userId, "ACTIVE");
        refresh(session.refreshToken()).andExpect(status().isUnauthorized());
    }

    /**
     * Two refreshes with the same token at once: the row lock serialises them, so exactly one
     * succeeds. The other then sees a revoked token, treats it as reuse and revokes the family, so
     * the winner's new token is revoked as well (strict theft detection; the frontend must
     * serialise refreshes across tabs).
     */
    @Test
    void concurrentRefreshWithTheSameTokenLetsExactlyOneSucceed_FR069() throws Exception {
        createUser(EMAIL);
        Session session = login(EMAIL);

        int threads = 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return refresh(session.refreshToken()).andReturn().getResponse();
                }));
            }
            start.countDown();
            List<MockHttpServletResponse> responses = new ArrayList<>();
            for (Future<MockHttpServletResponse> future : futures) {
                responses.add(future.get(30, TimeUnit.SECONDS));
            }

            List<MockHttpServletResponse> succeeded = responses.stream().filter(r -> r.getStatus() == 200).toList();
            assertThat(succeeded).hasSize(1);
            assertThat(responses).filteredOn(r -> r.getStatus() == 401).hasSize(1);

            String winnerToken = refreshTokenFrom(succeeded.get(0).getHeader(HttpHeaders.SET_COOKIE));
            refresh(winnerToken)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
            assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where revoked_at is null", Integer.class))
                .isZero();
        } finally {
            pool.shutdownNow();
        }
    }

    /** How the service stores refresh tokens: lower-case hex SHA-256. */
    private static String sha256Hex(String raw) throws Exception {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.US_ASCII)));
    }
}
