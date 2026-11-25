package lk.serveflow.identity.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.identity.internal.model.RefreshToken;
import lk.serveflow.identity.internal.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/** Mapping of {@code refresh_tokens} against the Flyway schema (ddl-auto: validate). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class RefreshTokenPersistenceTest {

    @Autowired
    UserRepository users;

    @Autowired
    RefreshTokenRepository tokens;

    @Autowired
    EntityManager em;

    User user;

    @BeforeEach
    void seed() {
        user = users.save(new User("token-owner@example.lk", "x", "Token Owner"));
    }

    @Test
    void roundTripsEveryMappedField() {
        UUID family = UUID.randomUUID();
        Instant expiresAt = Instant.parse("2026-12-01T00:00:00.654321Z");
        Instant revokedAt = Instant.parse("2026-11-20T10:30:00.000001Z");
        RefreshToken token = new RefreshToken(user.getId(), "a".repeat(128), family, expiresAt, "Mozilla/5.0 (POS)");
        token.setRevokedAt(revokedAt);
        tokens.save(token);
        em.flush();
        em.clear();

        RefreshToken reloaded = tokens.findByTokenHash("a".repeat(128)).orElseThrow();

        assertThat(reloaded).isNotSameAs(token).isEqualTo(token);
        assertThat(reloaded.getUserId()).isEqualTo(user.getId());
        assertThat(reloaded.getFamilyId()).isEqualTo(family);
        assertThat(reloaded.getExpiresAt()).isEqualTo(expiresAt);
        assertThat(reloaded.getRevokedAt()).isEqualTo(revokedAt);
        assertThat(reloaded.getUserAgent()).isEqualTo("Mozilla/5.0 (POS)");
        assertThat(reloaded.getCreatedAt()).isCloseTo(token.getCreatedAt(), within(1, ChronoUnit.MICROS));
    }

    @Test
    void findsAllTokensOfAFamily() {
        UUID family = UUID.randomUUID();
        Instant expiresAt = Instant.parse("2026-12-01T00:00:00Z");
        RefreshToken first = tokens.save(new RefreshToken(user.getId(), "hash-1", family, expiresAt, null));
        RefreshToken second = tokens.save(new RefreshToken(user.getId(), "hash-2", family, expiresAt, null));
        tokens.save(new RefreshToken(user.getId(), "hash-other", UUID.randomUUID(), expiresAt, null));
        em.flush();
        em.clear();

        assertThat(tokens.findAllByFamilyId(family)).containsExactlyInAnyOrder(first, second);
        assertThat(tokens.findByTokenHash("hash-1").orElseThrow().getRevokedAt()).isNull();
    }
}
