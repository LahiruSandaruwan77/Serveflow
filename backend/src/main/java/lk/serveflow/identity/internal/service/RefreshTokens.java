package lk.serveflow.identity.internal.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import lk.serveflow.identity.internal.model.RefreshToken;
import lk.serveflow.identity.internal.repository.RefreshTokenRepository;
import lk.serveflow.shared.config.ServeflowProperties;
import org.springframework.stereotype.Component;

/**
 * Creates opaque refresh tokens (ADR-03, NFR-006): 256 random bits from {@link SecureRandom},
 * Base64URL without padding (43 characters). Only the SHA-256 hash is stored, so a database leak
 * does not yield usable tokens. The raw value exists only in the {@code Set-Cookie} header.
 */
@Component
class RefreshTokens {

    static final int TOKEN_BYTES = 32;
    /** Length of a Base64URL-encoded {@value #TOKEN_BYTES}-byte token without padding. */
    static final int TOKEN_LENGTH = 43;
    private static final int USER_AGENT_MAX = 255;

    private final SecureRandom random = new SecureRandom();
    private final RefreshTokenRepository tokens;
    private final Clock clock;
    private final Duration ttl;

    RefreshTokens(RefreshTokenRepository tokens, Clock clock, ServeflowProperties properties) {
        this.tokens = tokens;
        this.clock = clock;
        this.ttl = properties.auth().refreshTokenTtl();
    }

    /** A raw token and when it expires. {@code toString} never prints the value. */
    record Issued(String rawToken, Instant expiresAt) {
        @Override
        public String toString() {
            return "Issued[rawToken=[REDACTED], expiresAt=" + expiresAt + "]";
        }
    }

    /** Stores a new token of {@code familyId} for the user; call inside a transaction. */
    Issued issue(UUID userId, UUID familyId, String userAgent) {
        String raw = newRawToken();
        Instant expiresAt = clock.instant().plus(ttl);
        tokens.save(new RefreshToken(userId, hash(raw), familyId, expiresAt, truncate(userAgent)));
        return new Issued(raw, expiresAt);
    }

    Duration ttl() {
        return ttl;
    }

    String newRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Lower-case hex SHA-256 of the raw token (64 characters). */
    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);   // required of every JVM
        }
    }

    /** Whether the value could be one of our tokens; anything else is rejected without a lookup. */
    static boolean isWellFormed(String rawToken) {
        if (rawToken == null || rawToken.length() != TOKEN_LENGTH) {
            return false;
        }
        for (int i = 0; i < rawToken.length(); i++) {
            char c = rawToken.charAt(i);
            boolean base64Url = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                || c == '-' || c == '_';
            if (!base64Url) {
                return false;
            }
        }
        return true;
    }

    private static String truncate(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return null;
        }
        return userAgent.length() <= USER_AGENT_MAX ? userAgent : userAgent.substring(0, USER_AGENT_MAX);
    }
}
