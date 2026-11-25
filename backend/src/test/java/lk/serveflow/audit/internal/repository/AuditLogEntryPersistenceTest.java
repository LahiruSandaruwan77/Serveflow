package lk.serveflow.audit.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.audit.internal.model.AuditLogEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Mapping of {@code audit_logs} (jsonb details, inet ip_address) against the Flyway schema. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AuditLogEntryPersistenceTest {

    @Autowired
    AuditLogEntryRepository entries;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @ParameterizedTest
    @ValueSource(strings = {"203.0.113.7", "2001:db8::1"})
    void roundTripsIpAddressAsInet(String ip) throws Exception {
        UUID entityId = UUID.randomUUID();
        AuditLogEntry entry = entries.save(new AuditLogEntry(null, null, "PLATFORM_TEST", "TENANT", entityId,
            Map.of("reason", "test", "count", 3), InetAddress.getByName(ip)));
        em.flush();
        em.clear();

        AuditLogEntry reloaded = entries.findById(entry.getId()).orElseThrow();

        assertThat(reloaded.getIpAddress()).isEqualTo(InetAddress.getByName(ip));
        assertThat(reloaded.getAction()).isEqualTo("PLATFORM_TEST");
        assertThat(reloaded.getEntityType()).isEqualTo("TENANT");
        assertThat(reloaded.getEntityId()).isEqualTo(entityId);
        assertThat(reloaded.getDetails()).containsEntry("reason", "test").containsEntry("count", 3);
        assertThat(reloaded.getCreatedAt()).isNotNull();

        Map<String, Object> row = jdbc.queryForMap("""
            select pg_typeof(ip_address)::text as ip_type, host(ip_address) as ip,
                   jsonb_typeof(details) as details_type, details ->> 'reason' as reason
            from audit_logs where id = ?""", entry.getId());
        assertThat(row.get("ip_type")).isEqualTo("inet");
        assertThat(row.get("ip")).isEqualTo(ip);
        assertThat(row.get("details_type")).isEqualTo("object");
        assertThat(row.get("reason")).isEqualTo("test");
    }

    @Test
    void ipAddressAndDetailsMayBeEmpty() {
        AuditLogEntry entry = entries.save(new AuditLogEntry(null, null, "SYSTEM_TEST", null, null, null, null));
        em.flush();
        em.clear();

        AuditLogEntry reloaded = entries.findById(entry.getId()).orElseThrow();

        assertThat(reloaded.getIpAddress()).isNull();
        assertThat(reloaded.getDetails()).isEmpty();
        assertThat(jdbc.queryForObject("select details::text from audit_logs where id = ?", String.class, entry.getId()))
            .isEqualTo("{}");
    }
}
