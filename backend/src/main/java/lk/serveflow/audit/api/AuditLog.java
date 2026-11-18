package lk.serveflow.audit.api;

/**
 * Records audit entries (FR-068). An entry is written in the caller's transaction, so it commits or
 * rolls back with the operation it describes; calling this without an active transaction fails.
 */
public interface AuditLog {

    void record(AuditEvent event);
}
