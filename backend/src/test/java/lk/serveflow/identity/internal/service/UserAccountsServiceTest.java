package lk.serveflow.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.identity.api.EmailTakenException;
import lk.serveflow.identity.api.NewUser;
import lk.serveflow.identity.api.UserAccounts;
import lk.serveflow.identity.api.UserSummary;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/** {@link UserAccounts} against PostgreSQL (NFR-002). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class UserAccountsServiceTest {

    @Autowired
    UserAccounts userAccounts;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void createsUserWithNormalisedEmailAndBcryptHash() {
        UserSummary summary = userAccounts.createUser(
            new NewUser("  Nimal@Example.LK ", "correct-horse-1", "Nimal Perera", "+94771234567"));

        Map<String, Object> row = jdbc.queryForMap(
            "select email::text as email, phone, password_hash from users where id = ?", summary.id());
        assertThat(row.get("email")).isEqualTo("nimal@example.lk");
        assertThat(summary.email()).isEqualTo("nimal@example.lk");
        assertThat(summary.fullName()).isEqualTo("Nimal Perera");
        assertThat(row.get("phone")).isEqualTo("+94771234567");
        String hash = (String) row.get("password_hash");
        assertThat(hash).startsWith("$2").contains("$12$");
        assertThat(passwordEncoder.matches("correct-horse-1", hash)).isTrue();
    }

    @Test
    void emailExistsIgnoresCaseAndWhitespace() {
        userAccounts.createUser(new NewUser("nimal@example.lk", "correct-horse-1", "Nimal Perera", null));

        assertThat(userAccounts.emailExists(" NIMAL@example.LK ")).isTrue();
        assertThat(userAccounts.emailExists("someone@example.lk")).isFalse();
    }

    @Test
    void findByEmailIgnoresCaseAndWhitespaceAndReturnsInactiveUsers() {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into users (id, email, password_hash, full_name, status) values (?, ?, 'x', 'Kamal', 'INACTIVE')",
            id, "kamal@example.lk");

        assertThat(userAccounts.findByEmail(" KAMAL@Example.lk ")).hasValueSatisfying(found -> {
            assertThat(found.id()).isEqualTo(id);
            assertThat(found.isActive()).isFalse();
        });
        assertThat(userAccounts.findByEmail("someone@example.lk")).isEmpty();
        assertThat(userAccounts.findByEmail(null)).isEmpty();
    }

    @Test
    void findUsersLoadsSeveralUsersAtOnceWithPhoneAndLastLogin() {
        UUID active = UUID.randomUUID();
        UUID inactive = UUID.randomUUID();
        Instant lastLogin = Instant.parse("2026-11-22T08:15:00Z");
        jdbc.update("""
            insert into users (id, email, password_hash, full_name, phone, last_login_at)
            values (?, 'kamal@example.lk', 'x', 'Kamal Silva', '+94771234567', ?)""", active, Timestamp.from(lastLogin));
        jdbc.update("insert into users (id, email, password_hash, full_name, status) values (?, 'sunil@example.lk', 'x', 'Sunil', 'INACTIVE')",
            inactive);

        List<UserSummary> found = userAccounts.findUsers(List.of(active, inactive, UUID.randomUUID(), active));

        assertThat(found).extracting(UserSummary::id).containsExactlyInAnyOrder(active, inactive);
        UserSummary kamal = found.stream().filter(u -> u.id().equals(active)).findFirst().orElseThrow();
        assertThat(kamal.phone()).isEqualTo("+94771234567");
        assertThat(kamal.lastLoginAt()).isEqualTo(lastLogin);
        UserSummary sunil = found.stream().filter(u -> u.id().equals(inactive)).findFirst().orElseThrow();
        assertThat(sunil.isActive()).isFalse();
        assertThat(sunil.phone()).isNull();
        assertThat(sunil.lastLoginAt()).isNull();
        assertThat(userAccounts.findUsers(List.of())).isEmpty();
    }

    /**
     * A concurrent registration inserted the same email after this request's {@code emailExists}
     * check: the unique constraint {@code uq_users_email} must still produce EMAIL_TAKEN, not a 500.
     */
    @Test
    void uniqueConstraintRaceBecomesEmailTaken() {
        jdbc.update("insert into users (id, email, password_hash, full_name) values (gen_random_uuid(), ?, 'x', 'Other')",
            "race@example.lk");

        assertThatThrownBy(() -> userAccounts.createUser(
                new NewUser("RACE@example.lk", "correct-horse-1", "Racer", null)))
            .isInstanceOf(EmailTakenException.class)
            .satisfies(ex -> assertThat(((EmailTakenException) ex).getCode()).isEqualTo("EMAIL_TAKEN"));
    }

    @Test
    void newUserToStringNeverContainsThePassword() {
        NewUser user = new NewUser("a@example.lk", "correct-horse-1", "A", null);

        assertThat(user.toString()).doesNotContain("correct-horse-1").contains("[REDACTED]");
    }
}
