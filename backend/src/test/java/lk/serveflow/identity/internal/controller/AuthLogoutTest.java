package lk.serveflow.identity.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import jakarta.servlet.http.Cookie;
import lk.serveflow.AuthIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/** {@code POST /api/v1/auth/logout} (FR-002, ADR-03, issue #15). */
class AuthLogoutTest extends AuthIntegrationTest {

    private static final String EMAIL = "nimal@example.lk";

    @Test
    void revokesTheFamilyAndClearsTheCookie_FR002() throws Exception {
        createUser(EMAIL);
        Session original = login(EMAIL);
        Session rotated = session(refresh(original.refreshToken()).andExpect(status().isOk()).andReturn());
        Session otherDevice = login(EMAIL);

        logout(rotated.refreshToken())
            .andExpect(status().isNoContent())
            .andExpect(content().string(""))
            .andExpect(refreshCookieCleared());

        refresh(rotated.refreshToken()).andExpect(status().isUnauthorized());
        // Only the other device's token is still active.
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where revoked_at is null", Integer.class))
            .isEqualTo(1);
        refresh(otherDevice.refreshToken()).andExpect(status().isOk());
    }

    @Test
    void withoutACookieStillReturns204AndClearsIt() throws Exception {
        logout(null)
            .andExpect(status().isNoContent())
            .andExpect(refreshCookieCleared());
    }

    @Test
    void withAnUnknownOrMalformedCookieStillReturns204() throws Exception {
        logout("A".repeat(43)).andExpect(status().isNoContent());
        logout("garbage").andExpect(status().isNoContent());
    }

    @Test
    void isIdempotent() throws Exception {
        createUser(EMAIL);
        Session session = login(EMAIL);

        logout(session.refreshToken()).andExpect(status().isNoContent());
        logout(session.refreshToken()).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where revoked_at is null", Integer.class)).isZero();
    }

    @Test
    void worksWithAnExpiredAccessTokenInTheHeader() throws Exception {
        createUser(EMAIL);
        Session session = login(EMAIL);
        clock.advance(Duration.ofHours(1));

        mvc.perform(post(LOGOUT)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                .cookie(new Cookie(COOKIE, session.refreshToken())))
            .andExpect(status().isNoContent());
        refresh(session.refreshToken()).andExpect(status().isUnauthorized());
    }
}
