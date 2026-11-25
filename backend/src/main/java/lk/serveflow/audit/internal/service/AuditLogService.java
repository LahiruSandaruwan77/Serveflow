package lk.serveflow.audit.internal.service;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.audit.internal.model.AuditLogEntry;
import lk.serveflow.audit.internal.repository.AuditLogEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class AuditLogService implements AuditLog {

    private final AuditLogEntryRepository entries;

    AuditLogService(AuditLogEntryRepository entries) {
        this.entries = entries;
    }

    /** MANDATORY: the entry must commit or roll back together with the audited operation. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditEvent event) {
        entries.save(new AuditLogEntry(event.tenantId(), event.actorUserId(), event.action(),
            event.entityType(), event.entityId(), event.details(), event.ipAddress()));
    }
}
