package lk.serveflow.audit.internal.repository;

import java.util.Optional;
import java.util.UUID;

import lk.serveflow.audit.internal.model.AuditLogEntry;
import org.springframework.data.repository.Repository;

/** Append-only: no update or delete (BR-016). Tenant-scoped finders come with the audit viewer (FR-094). */
public interface AuditLogEntryRepository extends Repository<AuditLogEntry, UUID> {

    <S extends AuditLogEntry> S save(S entry);

    Optional<AuditLogEntry> findById(UUID id);
}
