package lk.serveflow.audit.internal.model;

import java.net.InetAddress;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lk.serveflow.shared.persistence.BaseEntity;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * One row of {@code audit_logs} (FR-068). Written once and never changed or deleted (BR-016).
 *
 * <p>{@code details} is {@code jsonb} and {@code ip_address} is {@code inet}; the JDBC type codes
 * make Hibernate bind them as those types rather than as {@code varchar}.
 */
@Entity
@Immutable
@Table(name = "audit_logs")
public class AuditLogEntry extends BaseEntity {

    @Column(name = "tenant_id", updatable = false)
    private UUID tenantId;

    @Column(name = "actor_user_id", updatable = false)
    private UUID actorUserId;

    @Column(name = "action", nullable = false, updatable = false, length = 80)
    private String action;

    @Column(name = "entity_type", updatable = false, length = 50)
    private String entityType;

    @Column(name = "entity_id", updatable = false)
    private UUID entityId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "details", nullable = false, updatable = false, columnDefinition = "jsonb")
    private Map<String, Object> details = new HashMap<>();

    @JdbcTypeCode(SqlTypes.INET)
    @Column(name = "ip_address", updatable = false, columnDefinition = "inet")
    private InetAddress ipAddress;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AuditLogEntry() {
    }

    public AuditLogEntry(UUID tenantId, UUID actorUserId, String action, String entityType, UUID entityId,
                         Map<String, Object> details, InetAddress ipAddress) {
        super(UUID.randomUUID());
        this.tenantId = tenantId;
        this.actorUserId = actorUserId;
        this.action = Objects.requireNonNull(action, "action");
        this.entityType = entityType;
        this.entityId = entityId;
        this.details = details == null ? new HashMap<>() : new HashMap<>(details);
        this.ipAddress = ipAddress;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getActorUserId() {
        return actorUserId;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public Map<String, Object> getDetails() {
        return Map.copyOf(details);
    }

    public InetAddress getIpAddress() {
        return ipAddress;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
