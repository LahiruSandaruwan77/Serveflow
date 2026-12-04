package lk.serveflow.shared.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Application settings under the {@code serveflow.*} prefix.
 *
 * @param cors            allowed browser origins for the frontend (NFR-030)
 * @param auth            token and cookie settings (ADR-03, NFR-006)
 * @param frontendBaseUrl base URL of the frontend, e.g. {@code https://app.serveflow.lk}, from
 *                        {@code FRONTEND_BASE_URL}; links sent to people are built from it by
 *                        {@link FrontendLinks}, which refuses to start without a valid value
 * @param invitations     staff invitation settings (FR-074)
 */
@ConfigurationProperties(prefix = "serveflow")
public record ServeflowProperties(
        Cors cors,
        @DefaultValue Auth auth,
        String frontendBaseUrl,
        @DefaultValue Invitations invitations) {

    public record Cors(List<String> allowedOrigins) {
    }

    /**
     * @param jwtSecret       HS256 signing key from {@code JWT_SECRET}, at least 32 UTF-8 bytes
     *                        ({@link JwtConfig} refuses to start otherwise)
     * @param accessTokenTtl  access-token lifetime (NFR-006: 15 minutes)
     * @param refreshTokenTtl refresh-token lifetime (NFR-006: 14 days)
     * @param cookieSecure    whether the refresh cookie carries {@code Secure}; only {@code false}
     *                        for local HTTP development
     * @param passwordResetTtl password-reset link lifetime (FR-075, decision D5: 24 hours)
     */
    public record Auth(
            String jwtSecret,
            @DefaultValue("15m") Duration accessTokenTtl,
            @DefaultValue("14d") Duration refreshTokenTtl,
            @DefaultValue("true") boolean cookieSecure,
            @DefaultValue("24h") Duration passwordResetTtl) {

        @Override
        public String toString() {
            return "Auth[jwtSecret=[REDACTED], accessTokenTtl=" + accessTokenTtl
                + ", refreshTokenTtl=" + refreshTokenTtl + ", cookieSecure=" + cookieSecure
                + ", passwordResetTtl=" + passwordResetTtl + "]";
        }
    }

    /** @param ttl how long an invitation link stays usable (FR-074: 72 hours) */
    public record Invitations(@DefaultValue("72h") Duration ttl) {
    }
}
