package lk.serveflow.shared.config;

import java.net.URI;
import java.util.Objects;

import org.springframework.stereotype.Component;

/**
 * Builds links into the frontend that are handed to people, e.g. by WhatsApp or email (FR-074,
 * FR-075).
 * The base is {@code serveflow.frontend-base-url} ({@code FRONTEND_BASE_URL}) without trailing
 * slashes.
 *
 * <p>The application refuses to start without an absolute {@code http} or {@code https} base URL,
 * like {@link JwtConfig} does for the signing key: a link to the wrong host would be useless or
 * would leak tokens to it. The dev profile supplies {@code http://localhost:3000}.
 */
@Component
public class FrontendLinks {

    private final String base;

    public FrontendLinks(ServeflowProperties properties) {
        this.base = validBase(properties.frontendBaseUrl());
    }

    /** {@code {base}/invitations/{token}}: the page where an invitee joins a tenant. */
    public String invitation(String rawToken) {
        Objects.requireNonNull(rawToken, "rawToken");
        return base + "/invitations/" + rawToken;
    }

    /**
     * {@code {base}/reset-password/{token}}: the page where a staff member sets a new password with a
     * reset link (FR-075). The page posts the token to {@code POST /api/v1/auth/password-reset/{token}}.
     */
    public String passwordReset(String rawToken) {
        Objects.requireNonNull(rawToken, "rawToken");
        return base + "/reset-password/" + rawToken;
    }

    static String validBase(String configured) {
        String value = configured == null ? "" : configured.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException ex) {
            uri = null;
        }
        if (uri == null || uri.getHost() == null
                || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalStateException("FRONTEND_BASE_URL (serveflow.frontend-base-url) must be set to the "
                + "frontend's absolute http(s) URL, e.g. https://app.serveflow.lk");
        }
        return value;
    }
}
