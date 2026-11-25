package lk.serveflow.audit.api;

import java.net.InetAddress;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * One audit entry.
 *
 * @param tenantId    {@code null} for platform actions
 * @param actorUserId {@code null} for system or customer actions
 * @param action      stable upper-case name, e.g. {@code TENANT_REGISTERED}
 * @param details     JSON-serialisable values; never passwords, hashes or tokens
 * @param ipAddress   client address, may be {@code null}
 */
public record AuditEvent(
        UUID tenantId,
        UUID actorUserId,
        String action,
        String entityType,
        UUID entityId,
        Map<String, Object> details,
        InetAddress ipAddress) {

    public AuditEvent {
        Objects.requireNonNull(action, "action");
        details = details == null ? Map.of() : Map.copyOf(details);
    }
}
