package lk.serveflow.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

import lk.serveflow.MutableClock;
import lk.serveflow.identity.internal.repository.RefreshTokenRepository;
import lk.serveflow.shared.config.ServeflowProperties;
import org.junit.jupiter.api.Test;

/** Refresh-token format and hashing (ADR-03, NFR-006). */
class RefreshTokensTest {

    private final RefreshTokens tokens = new RefreshTokens(mock(RefreshTokenRepository.class),
        new MutableClock(Instant.parse("2026-01-01T00:00:00Z")),
        new ServeflowProperties(null, new ServeflowProperties.Auth("x", Duration.ofMinutes(15), Duration.ofDays(14), true,
            Duration.ofHours(24)), "http://localhost:3000", new ServeflowProperties.Invitations(Duration.ofHours(72))));

    @Test
    void rawTokenIs256RandomBitsInBase64UrlWithoutPadding() {
        String raw = tokens.newRawToken();
        assertThat(raw).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(Base64.getUrlDecoder().decode(raw)).hasSize(32);
        assertThat(RefreshTokens.isWellFormed(raw)).isTrue();
    }

    @Test
    void rawTokensAreUnique() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            assertThat(seen.add(tokens.newRawToken())).isTrue();
        }
    }

    @Test
    void hashIsHexSha256() {
        // SHA-256("abc") from FIPS 180-2
        assertThat(RefreshTokens.hash("abc"))
            .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        String raw = tokens.newRawToken();
        assertThat(RefreshTokens.hash(raw)).hasSize(64).isNotEqualTo(raw).isEqualTo(RefreshTokens.hash(raw));
    }

    @Test
    void rejectsValuesThatCannotBeOurTokens() {
        assertThat(RefreshTokens.isWellFormed(null)).isFalse();
        assertThat(RefreshTokens.isWellFormed("")).isFalse();
        assertThat(RefreshTokens.isWellFormed("A".repeat(42))).isFalse();
        assertThat(RefreshTokens.isWellFormed("A".repeat(44))).isFalse();
        assertThat(RefreshTokens.isWellFormed("A".repeat(42) + "=")).isFalse();
        assertThat(RefreshTokens.isWellFormed("A".repeat(42) + "+")).isFalse();
        assertThat(RefreshTokens.isWellFormed("A".repeat(43))).isTrue();
    }

    @Test
    void issuedToStringHidesTheToken() {
        assertThat(new RefreshTokens.Issued("secret-value", Instant.EPOCH).toString()).doesNotContain("secret-value");
    }
}
