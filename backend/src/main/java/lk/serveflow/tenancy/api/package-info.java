/**
 * Public API of the tenancy module: the per-request {@link lk.serveflow.tenancy.api.TenantContext}
 * and the {@link lk.serveflow.tenancy.api.TenantAccess} role, branch and restaurant checks every tenant-scoped
 * module uses (ADR-02, BR-003, BR-004), with the {@link lk.serveflow.tenancy.api.BranchRef} a branch check
 * can return (BR-006), and the {@link lk.serveflow.tenancy.api.OrderActivityPort} the
 * ordering module implements so tenancy never reads orders itself (FR-072), and the
 * {@link lk.serveflow.tenancy.api.InvitationNotifier} an email module may implement to deliver
 * staff invitations (FR-074).
 */
@org.springframework.modulith.NamedInterface("api")
package lk.serveflow.tenancy.api;
