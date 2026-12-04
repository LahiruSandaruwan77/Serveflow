package lk.serveflow.identity.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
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

import lk.serveflow.identity.api.AccountInactiveException;
import lk.serveflow.identity.api.IssuedResetLink;
import lk.serveflow.identity.api.PasswordResetService;
import lk.serveflow.shared.testsupport.TenantIsolationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Password-reset links: {@code PasswordResetService.issue} and
 * {@code POST /api/v1/auth/password-reset/{token}} (FR-075, FR-068, NFR-006, NFR-008, ADR-03, issue #30).
 * Links are issued by {@link Persona#OWNER_A} in tenant A for {@link Persona#CASHIER_A1}.
 */
class PasswordResetTest extends TenantIsolationTest {

    private static final String NEW_PASSWORD = "new-horse-battery-2";
    private static final String RESET_LINK_INVALID = "RESET_LINK_INVALID";
    private static final InetAddress ISSUER_IP = InetAddress.getLoopbackAddress();

    @Autowired
    PasswordResetService resets;

    @Autowired
    PlatformTransactionManager transactionManager;

    private UUID cashier() {
        return userId(Persona.CASHIER_A1);
    }

    private IssuedResetLink issueForCashier() {
        return resets.issue(tenantA, userId(Persona.OWNER_A), cashier(), ISSUER_IP);
    }

    private int auditCount(String action) {
        return jdbc.queryForObject("select count(*) from audit_logs where action = ?", Integer.class, action);
    }

    private static String sha256Hex(String raw) throws Exception {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.US_ASCII)));
    }

    // ---------------------------------------------------------------- issue

    @Test
    void issueStoresOnlyTheHashWithA24HourExpiry_FR075_NFR008() throws Exception {
        IssuedResetLink link = issueForCashier();

        assertThat(link.rawToken()).matches("[A-Za-z0-9_-]{43}");
        assertThat(link.expiresAt()).isEqualTo(clock.instant().plus(Duration.ofHours(24)));
        assertThat(link.toString()).doesNotContain(link.rawToken());

        Map<String, Object> row = jdbc.queryForMap("select * from password_reset_tokens");
        assertThat(row.get("user_id")).isEqualTo(cashier());
        assertThat(row.get("created_by")).isEqualTo(userId(Persona.OWNER_A));
        assertThat(row.get("token_hash")).isEqualTo(sha256Hex(link.rawToken()));
        assertThat(((Timestamp) row.get("expires_at")).toInstant()).isEqualTo(link.expiresAt());
        assertThat(row.get("used_at")).isNull();
        assertThat(row.get("revoked_at")).isNull();
        assertThat(jdbc.queryForObject("select count(*) from password_reset_tokens where token_hash = ?",
            Integer.class, link.rawToken())).isZero();
    }

    @Test
    void issueIsAuditedWithTenantIssuerAndTargetButNoSecret_FR068() throws Exception {
        IssuedResetLink link = issueForCashier();

        Map<String, Object> audit = jdbc.queryForMap("""
            select tenant_id, actor_user_id, entity_type, entity_id, ip_address::text as ip, details::text as details
            from audit_logs where action = 'PASSWORD_RESET_ISSUED'
            """);
        assertThat(audit.get("tenant_id")).isEqualTo(tenantA);
        assertThat(audit.get("actor_user_id")).isEqualTo(userId(Persona.OWNER_A));
        assertThat(audit.get("entity_type")).isEqualTo("USER");
        assertThat(audit.get("entity_id")).isEqualTo(cashier());
        assertThat((String) audit.get("ip")).startsWith("127.0.0.1");
        var details = JSON.readTree(audit.get("details").toString());
        assertThat(details.get("targetUserId").asString()).isEqualTo(cashier().toString());
        assertThat(details.get("expiresAt").asString()).isEqualTo(link.expiresAt().toString());
        assertThat(audit.get("details").toString())
            .doesNotContain(link.rawToken()).doesNotContain(sha256Hex(link.rawToken()));
    }

    @Test
    void issueJoinsTheCallersTransaction() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        tx.executeWithoutResult(status -> {
            issueForCashier();
            status.setRollbackOnly();
        });

        assertThat(jdbc.queryForObject("select count(*) from password_reset_tokens", Integer.class)).isZero();
        assertThat(auditCount("PASSWORD_RESET_ISSUED")).isZero();
    }

    @Test
    void issueRefusesAnInactiveUserAndAnUnknownOne() {
        setUserStatus(cashier(), "INACTIVE");

        assertThatThrownBy(this::issueForCashier).isInstanceOf(AccountInactiveException.class);
        assertThatThrownBy(() -> resets.issue(tenantA, userId(Persona.OWNER_A), UUID.randomUUID(), null))
            .isInstanceOf(IllegalArgumentException.class);

        assertThat(jdbc.queryForObject("select count(*) from password_reset_tokens", Integer.class)).isZero();
        assertThat(auditCount("PASSWORD_RESET_ISSUED")).isZero();
    }

    // --------------------------------------------------------------- redeem

    @Test
    void redeemSetsThePasswordAndEndsEverySession_FR075_ADR03() throws Exception {
        UUID cashier = cashier();
        Session first = login(Persona.CASHIER_A1.email);
        Session second = login(Persona.CASHIER_A1.email);
        setMustChangePassword(cashier, true);
        IssuedResetLink link = issueForCashier();

        // Public: no access token. Does not log in: no body, no cookie.
        resetPassword(link.rawToken(), NEW_PASSWORD)
            .andExpect(status().isNoContent())
            .andExpect(content().string(""))
            .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

        loginRequest(Persona.CASHIER_A1.email, PASSWORD).andExpect(status().isUnauthorized());
        loginRequest(Persona.CASHIER_A1.email, NEW_PASSWORD).andExpect(status().isOk());
        assertThat(passwordMatches(NEW_PASSWORD, storedPasswordHash(cashier))).isTrue();
        assertThat(mustChangePassword(cashier)).isFalse();

        refresh(first.refreshToken()).andExpect(problem(401, "INVALID_REFRESH_TOKEN"));
        refresh(second.refreshToken()).andExpect(problem(401, "INVALID_REFRESH_TOKEN"));

        Timestamp usedAt = jdbc.queryForObject("select used_at from password_reset_tokens", Timestamp.class);
        assertThat(usedAt.toInstant()).isCloseTo(clock.instant(), within(1, ChronoUnit.MILLIS));
    }

    @Test
    void redeemIsAuditedWithoutSecrets_FR068() throws Exception {
        IssuedResetLink link = issueForCashier();

        resetPassword(link.rawToken(), NEW_PASSWORD).andExpect(status().isNoContent());

        Map<String, Object> audit = jdbc.queryForMap("""
            select tenant_id, actor_user_id, entity_type, entity_id, details::text as details
            from audit_logs where action = 'PASSWORD_RESET_COMPLETED'
            """);
        assertThat(audit.get("tenant_id")).isNull();
        assertThat(audit.get("actor_user_id")).isEqualTo(cashier());
        assertThat(audit.get("entity_type")).isEqualTo("USER");
        assertThat(audit.get("entity_id")).isEqualTo(cashier());
        for (String secret : List.of(link.rawToken(), sha256Hex(link.rawToken()), NEW_PASSWORD,
                storedPasswordHash(cashier()))) {
            assertThat(audit.get("details").toString()).doesNotContain(secret);
        }
    }

    @Test
    void aLinkWorksOnlyOnce() throws Exception {
        IssuedResetLink link = issueForCashier();
        resetPassword(link.rawToken(), NEW_PASSWORD).andExpect(status().isNoContent());

        resetPassword(link.rawToken(), "another-password-3").andExpect(problem(410, RESET_LINK_INVALID));

        loginRequest(Persona.CASHIER_A1.email, NEW_PASSWORD).andExpect(status().isOk());
        assertThat(auditCount("PASSWORD_RESET_COMPLETED")).isEqualTo(1);
    }

    @Test
    void aLinkWorksForJustUnder24Hours_FR075() throws Exception {
        IssuedResetLink link = issueForCashier();
        clock.advance(Duration.ofHours(24).minusSeconds(1));

        resetPassword(link.rawToken(), NEW_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void anExpiredLinkIs410_FR075() throws Exception {
        IssuedResetLink link = issueForCashier();
        clock.advance(Duration.ofHours(24));

        resetPassword(link.rawToken(), NEW_PASSWORD).andExpect(problem(410, RESET_LINK_INVALID));

        assertThat(storedPasswordHash(cashier())).isEqualTo(passwordHash());
        assertThat(auditCount("PASSWORD_RESET_COMPLETED")).isZero();
    }

    @Test
    void aNewerLinkRevokesTheOlderOne() throws Exception {
        IssuedResetLink older = issueForCashier();
        IssuedResetLink newer = issueForCashier();

        resetPassword(older.rawToken(), NEW_PASSWORD).andExpect(problem(410, RESET_LINK_INVALID));
        resetPassword(newer.rawToken(), NEW_PASSWORD).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("select revoked_at is not null from password_reset_tokens where token_hash = ?",
            Boolean.class, sha256Hex(older.rawToken()))).isTrue();
        assertThat(jdbc.queryForObject("select revoked_at is null from password_reset_tokens where token_hash = ?",
            Boolean.class, sha256Hex(newer.rawToken()))).isTrue();
    }

    @Test
    void aNewLinkForAnotherUserRevokesNothing() throws Exception {
        IssuedResetLink cashiers = issueForCashier();
        resets.issue(tenantA, userId(Persona.OWNER_A), userId(Persona.MANAGER_A1), null);

        resetPassword(cashiers.rawToken(), NEW_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void everyInvalidLinkGetsTheSameBody() throws Exception {
        IssuedResetLink used = issueForCashier();
        resetPassword(used.rawToken(), NEW_PASSWORD).andExpect(status().isNoContent());

        String usedBody = resetPassword(used.rawToken(), NEW_PASSWORD)
            .andExpect(problem(410, RESET_LINK_INVALID))
            .andReturn().getResponse().getContentAsString();
        // The token is not repeated back in "instance".
        assertThat(JSON.readTree(usedBody).get("instance").asString())
            .isEqualTo("/api/v1/auth/password-reset/REDACTED");
        assertThat(usedBody).doesNotContain(used.rawToken());

        for (String token : List.of("not-a-token", "A".repeat(42), "A".repeat(44), "A".repeat(43),
                "A".repeat(42) + "=")) {
            String body = resetPassword(token, NEW_PASSWORD)
                .andExpect(problem(410, RESET_LINK_INVALID))
                .andReturn().getResponse().getContentAsString();
            assertThat(body).as("token %s", token).isEqualTo(usedBody);
        }
    }

    @Test
    void anInactiveUsersLinkIs410() throws Exception {
        IssuedResetLink link = issueForCashier();
        setUserStatus(cashier(), "INACTIVE");

        resetPassword(link.rawToken(), NEW_PASSWORD).andExpect(problem(410, RESET_LINK_INVALID));

        assertThat(storedPasswordHash(cashier())).isEqualTo(passwordHash());
        assertThat(jdbc.queryForObject("select used_at from password_reset_tokens", Timestamp.class)).isNull();
    }

    @Test
    void anInvalidPasswordIs400AndDoesNotUseTheLink_NFR002() throws Exception {
        IssuedResetLink link = issueForCashier();

        resetPassword(link.rawToken(), "short-7")
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.newPassword").value("must be at least 8 characters"));
        resetPassword(link.rawToken(), "é".repeat(37))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.newPassword").exists());
        resetPassword(link.rawToken(), null)
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.newPassword").exists());
        String malformed = mvc.perform(post(PASSWORD_RESET, link.rawToken())
                .contentType(MediaType.APPLICATION_JSON).content("{"))
            .andExpect(problem(400, "MALFORMED_REQUEST"))
            .andReturn().getResponse().getContentAsString();
        assertThat(malformed).doesNotContain(link.rawToken());

        resetPassword(link.rawToken(), NEW_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void aStaleAuthorizationHeaderIsIgnored() throws Exception {
        IssuedResetLink link = issueForCashier();

        mvc.perform(post(PASSWORD_RESET, link.rawToken())
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-valid-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newPassword\":\"" + NEW_PASSWORD + "\"}"))
            .andExpect(status().isNoContent());
    }

    /** The row lock serialises two redemptions of one link: the second sees it used. */
    @Test
    void concurrentRedemptionsLetExactlyOneSucceed() throws Exception {
        IssuedResetLink link = issueForCashier();

        int threads = 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                String password = "concurrent-password-" + i;
                futures.add(pool.submit(() -> {
                    start.await();
                    return resetPassword(link.rawToken(), password).andReturn().getResponse();
                }));
            }
            start.countDown();
            List<MockHttpServletResponse> responses = new ArrayList<>();
            for (Future<MockHttpServletResponse> future : futures) {
                responses.add(future.get(30, TimeUnit.SECONDS));
            }

            assertThat(responses).filteredOn(r -> r.getStatus() == 204).hasSize(1);
            assertThat(responses).filteredOn(r -> r.getStatus() == 410).hasSize(1);
            assertThat(auditCount("PASSWORD_RESET_COMPLETED")).isEqualTo(1);
            String hash = storedPasswordHash(cashier());
            assertThat(passwordMatches("concurrent-password-0", hash) ^ passwordMatches("concurrent-password-1", hash))
                .isTrue();
        } finally {
            pool.shutdownNow();
        }
    }
}
