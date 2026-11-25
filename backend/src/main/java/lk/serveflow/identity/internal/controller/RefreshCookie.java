package lk.serveflow.identity.internal.controller;

import java.time.Duration;

import lk.serveflow.shared.config.ServeflowProperties;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * The {@code sf_refresh} cookie (ADR-03): {@code HttpOnly} so scripts cannot read it,
 * {@code SameSite=Strict} so cross-site requests never carry it, and {@code Path=/api/v1/auth} so it
 * is only sent to the refresh and logout endpoints. {@code Secure} comes from
 * {@code serveflow.auth.cookie-secure}, which is only off for local HTTP development.
 */
@Component
class RefreshCookie {

    static final String NAME = "sf_refresh";
    static final String PATH = "/api/v1/auth";

    private final boolean secure;

    RefreshCookie(ServeflowProperties properties) {
        this.secure = properties.auth().cookieSecure();
    }

    String issue(String rawToken, Duration maxAge) {
        return build(rawToken, maxAge).toString();
    }

    /** Same name, path and attributes with {@code Max-Age=0}, so the browser deletes it. */
    String clear() {
        return build("", Duration.ZERO).toString();
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Strict")
            .path(PATH)
            .maxAge(maxAge)
            .build();
    }
}
