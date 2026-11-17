package lk.serveflow.tenancy.internal.repository;

import java.util.Optional;
import java.util.UUID;

import lk.serveflow.tenancy.internal.model.Tenant;
import org.springframework.data.repository.Repository;

/** Tenants are a global table. No delete: tenants are suspended (ADR-12, BR-031). */
public interface TenantRepository extends Repository<Tenant, UUID> {

    <S extends Tenant> S save(S tenant);

    /** Saves and flushes, so a duplicate slug surfaces here as {@code DataIntegrityViolationException}. */
    <S extends Tenant> S saveAndFlush(S tenant);

    Optional<Tenant> findById(UUID id);

    Optional<Tenant> findBySlug(String slug);

    boolean existsBySlug(String slug);
}
