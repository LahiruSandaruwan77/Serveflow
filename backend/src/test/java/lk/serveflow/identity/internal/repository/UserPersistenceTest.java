package lk.serveflow.identity.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.identity.internal.model.PlatformRole;
import lk.serveflow.identity.internal.model.User;
import lk.serveflow.identity.internal.model.UserStatus;
import lk.serveflow.shared.Emails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mapping of {@code users} against the Flyway schema (ddl-auto: validate).
 *
 * <p>Each test makes at most one statement the database rejects (PostgreSQL aborts the
 * transaction afterwards) and flushes explicitly so constraint errors surface in the test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class UserPersistenceTest {

    @Autowired
    UserRepository users;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void roundTripsEveryMappedField() {
        Instant lastLogin = Instant.parse("2026-11-17T08:15:30.123456Z");
        User user = new User("  Nimal.Perera@Example.LK ", "$2a$10$hash", "Nimal Perera");
        user.setPhone("+94771234567");
        user.setPlatformRole(PlatformRole.SUPER_ADMIN);
        user.setStatus(UserStatus.INACTIVE);
        user.setMustChangePassword(true);
        user.setLastLoginAt(lastLogin);
        users.save(user);
        em.flush();
        em.clear();

        User reloaded = users.findById(user.getId()).orElseThrow();

        assertThat(reloaded).isNotSameAs(user).isEqualTo(user);
        assertThat(reloaded.getEmail()).isEqualTo("nimal.perera@example.lk");
        assertThat(reloaded.getPasswordHash()).isEqualTo("$2a$10$hash");
        assertThat(reloaded.getFullName()).isEqualTo("Nimal Perera");
        assertThat(reloaded.getPhone()).isEqualTo("+94771234567");
        assertThat(reloaded.getPlatformRole()).isEqualTo(PlatformRole.SUPER_ADMIN);
        assertThat(reloaded.getStatus()).isEqualTo(UserStatus.INACTIVE);
        assertThat(reloaded.isMustChangePassword()).isTrue();
        assertThat(reloaded.getLastLoginAt()).isEqualTo(lastLogin);
        assertThat(reloaded.getCreatedAt()).isCloseTo(user.getCreatedAt(), within(1, ChronoUnit.MICROS));
        assertThat(reloaded.getUpdatedAt()).isCloseTo(user.getUpdatedAt(), within(1, ChronoUnit.MICROS));
    }

    @Test
    void newUserGetsSchemaDefaults() {
        User user = users.save(new User("defaults@example.lk", "x", "Defaults"));
        em.flush();
        em.clear();

        User reloaded = users.findById(user.getId()).orElseThrow();

        assertThat(reloaded.getPlatformRole()).isEqualTo(PlatformRole.NONE);
        assertThat(reloaded.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(reloaded.isMustChangePassword()).isFalse();
        assertThat(reloaded.getPhone()).isNull();
        assertThat(reloaded.getLastLoginAt()).isNull();
    }

    @Test
    void saveOnNewEntityInsertsInsteadOfMerging() {
        User user = new User("new@example.lk", "x", "New User");
        assertThat(user.isNew()).isTrue();

        User saved = users.save(user);

        // merge() would return a managed copy; persist() keeps the same instance
        assertThat(saved).isSameAs(user);
        assertThat(em.contains(user)).isTrue();
        // A second save before the flush is still a persist() of a managed entity: a no-op.
        assertThat(users.save(user)).isSameAs(user);

        // @PostPersist runs after the INSERT, which Hibernate defers to the flush.
        em.flush();
        assertThat(user.isNew()).isFalse();
        em.clear();
        Integer rows = jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ?", Integer.class, user.getId());
        assertThat(rows).isEqualTo(1);
        assertThat(users.findById(user.getId()).orElseThrow().isNew()).isFalse();
    }

    @Test
    void findByEmailMatchesWhenCallerNormalisesMixedCaseInput() {
        users.save(new User("kamal@example.lk", "x", "Kamal"));
        em.flush();
        em.clear();

        String lookup = Emails.normalize("  KAMAL@Example.LK ");

        assertThat(users.findByEmail(lookup)).isPresent();
        assertThat(users.existsByEmail(lookup)).isTrue();
        assertThat(users.existsByEmail("nobody@example.lk")).isFalse();
    }

    @Test
    void duplicateEmailDifferingOnlyInCaseIsRejectedByCitext() {
        // Bypass Java normalisation to prove citext is the safety net for uniqueness.
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name) VALUES (?, 'Dup@Example.LK', 'x', 'First')",
            UUID.randomUUID());

        assertThatThrownBy(() -> users.saveAndFlush(new User("dup@example.lk", "x", "Second")))
            .isInstanceOf(DataIntegrityViolationException.class);
    }
}
