package lk.serveflow.tenancy.internal.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lk.serveflow.tenancy.internal.model.TenantMembership;
import org.springframework.data.repository.Repository;

/**
 * Tenant-owned (ADR-01): finders take the tenant id from the resolved tenant context, never
 * from request input. No delete: memberships are deactivated (ADR-12).
 */
public interface TenantMembershipRepository extends Repository<TenantMembership, UUID> {

    <S extends TenantMembership> S save(S membership);

    /**
     * Saves and flushes, so a duplicate (tenant, user) membership surfaces here as
     * {@code DataIntegrityViolationException}.
     */
    <S extends TenantMembership> S saveAndFlush(S membership);

    Optional<TenantMembership> findByTenantIdAndId(UUID tenantId, UUID id);

    List<TenantMembership> findAllByTenantId(UUID tenantId);

    Optional<TenantMembership> findByTenantIdAndUserId(UUID tenantId, UUID userId);

    /**
     * All tenants a user belongs to, for login and tenant switching (FR-019, FR-070). The only finder
     * not scoped by tenant: the caller is the authenticated user, before a tenant is chosen.
     */
    List<TenantMembership> findAllByUserId(UUID userId);
}
