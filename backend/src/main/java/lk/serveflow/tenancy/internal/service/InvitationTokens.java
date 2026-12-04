package lk.serveflow.tenancy.internal.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Invitation link tokens (FR-074): 256 random bits from {@link SecureRandom}, Base64URL without
 * padding (43 characters). Only the lower-case hex SHA-256 is stored ({@code token_hash}), so a
 * database leak does not yield usable links. Same format as identity's refresh and reset tokens,
 * which are private to that module.
 */
final class InvitationTokens {

    static final int TOKEN_BYTES = 32;
    /** Length of a Base64URL-encoded {@value #TOKEN_BYTES}-byte token without padding. */
    static final int TOKEN_LENGTH = 43;

    private static final SecureRandom RANDOM = new SecureRandom();

    private InvitationTokens() {
    }

    static String newRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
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
}
