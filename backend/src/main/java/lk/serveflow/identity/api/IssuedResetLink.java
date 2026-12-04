package lk.serveflow.identity.api;

import java.time.Instant;
import java.util.Objects;

/**
 * A newly issued password-reset link (FR-075). {@code rawToken} exists only here: the database keeps
 * its SHA-256 hash, so it can be shown to the issuer once and never again. {@code toString} never
 * prints it.
 *
 * @param rawToken  the token for {@code POST /api/v1/auth/password-reset/{token}}
 * @param expiresAt when the link stops working
 */
public record IssuedResetLink(String rawToken, Instant expiresAt) {

    public IssuedResetLink {
        Objects.requireNonNull(rawToken, "rawToken");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }

    @Override
    public String toString() {
        return "IssuedResetLink[rawToken=[REDACTED], expiresAt=" + expiresAt + "]";
    }
}
