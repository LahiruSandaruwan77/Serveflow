package lk.serveflow.identity.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.identity.internal.model.PasswordResetToken;
import lk.serveflow.identity.internal.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mapping of {@code password_reset_tokens} against the Flyway schema (ddl-auto: validate). Each test
 * makes at most one statement the database rejects (CONTRIBUTING.md, constraint tests).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class PasswordResetTokenPersistenceTest {

    private static final Instant NOW = Instant.parse("2026-11-20T10:00:00Z");

    @Autowired
    UserRepository users;

    @Autowired
    PasswordResetTokenRepository links;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    User owner;
    User cashier;

    @BeforeEach
    void seed() {
        owner = users.save(new User("reset-owner@example.lk", "x", "Reset Owner"));
        cashier = users.save(new User("reset-cashier@example.lk", "x", "Reset Cashier"));
    }

    @Test
    void roundTripsEveryMappedField() {
        Instant expiresAt = Instant.parse("2026-11-21T10:00:00.654321Z");
        Instant usedAt = Instant.parse("2026-11-20T12:30:00.000001Z");
        PasswordResetToken link = new PasswordResetToken(cashier.getId(), "a".repeat(128), owner.getId(), expiresAt);
        link.setUsedAt(usedAt);
        links.save(link);
        em.flush();
        em.clear();

        PasswordResetToken reloaded = links.findByTokenHash("a".repeat(128)).orElseThrow();

        assertThat(reloaded).isNotSameAs(link).isEqualTo(link);
        assertThat(reloaded.getUserId()).isEqualTo(cashier.getId());
        assertThat(reloaded.getCreatedBy()).isEqualTo(owner.getId());
        assertThat(reloaded.getExpiresAt()).isEqualTo(expiresAt);
        assertThat(reloaded.getUsedAt()).isEqualTo(usedAt);
        assertThat(reloaded.getRevokedAt()).isNull();
        assertThat(reloaded.getCreatedAt()).isCloseTo(link.getCreatedAt(), within(1, ChronoUnit.MICROS));
        assertThat(links.findForUpdateByTokenHash("a".repeat(128))).contains(reloaded);
    }

    @Test
    void redeemableOnlyWhileUnusedUnrevokedAndUnexpired() {
        PasswordResetToken link = new PasswordResetToken(cashier.getId(), "h", owner.getId(), NOW.plusSeconds(60));
        assertThat(link.isRedeemableAt(NOW)).isTrue();
        assertThat(link.isRedeemableAt(NOW.plusSeconds(60))).isFalse();

        link.setUsedAt(NOW);
        assertThat(link.isRedeemableAt(NOW)).isFalse();

        PasswordResetToken revoked = new PasswordResetToken(cashier.getId(), "h2", owner.getId(), NOW.plusSeconds(60));
        revoked.setRevokedAt(NOW);
        assertThat(revoked.isRedeemableAt(NOW)).isFalse();
    }

    @Test
    void revokesOnlyTheUsersOpenLinks() {
        PasswordResetToken open = links.save(new PasswordResetToken(cashier.getId(), "open", owner.getId(), NOW.plusSeconds(60)));
        PasswordResetToken used = new PasswordResetToken(cashier.getId(), "used", owner.getId(), NOW.plusSeconds(60));
        used.setUsedAt(NOW.minusSeconds(1));
        links.save(used);
        links.save(new PasswordResetToken(cashier.getId(), "expired", owner.getId(), NOW));
        links.save(new PasswordResetToken(owner.getId(), "other-user", owner.getId(), NOW.plusSeconds(60)));

        assertThat(links.revokeUnusedForUser(cashier.getId(), NOW)).isEqualTo(1);

        assertThat(links.findByTokenHash(open.getTokenHash()).orElseThrow().getRevokedAt()).isEqualTo(NOW);
        assertThat(links.findByTokenHash("used").orElseThrow().getRevokedAt()).isNull();
        assertThat(links.findByTokenHash("expired").orElseThrow().getRevokedAt()).isNull();
        assertThat(links.findByTokenHash("other-user").orElseThrow().getRevokedAt()).isNull();
    }

    @Test
    void rejectsADuplicateTokenHash() {
        links.save(new PasswordResetToken(cashier.getId(), "same-hash", owner.getId(), NOW));
        em.flush();

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO password_reset_tokens (user_id, token_hash, created_by, expires_at)
                VALUES (?, 'same-hash', ?, now())""", owner.getId(), owner.getId()))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("uq_password_reset_tokens_hash");
    }
}
