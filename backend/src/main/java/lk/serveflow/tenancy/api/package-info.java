/**
 * Public API of the tenancy module: the per-request {@link lk.serveflow.tenancy.api.TenantContext}
 * and the {@link lk.serveflow.tenancy.api.TenantAccess} role and branch checks every tenant-scoped
 * module uses (ADR-02, BR-003, BR-004).
 */
@org.springframework.modulith.NamedInterface("api")
package lk.serveflow.tenancy.api;
