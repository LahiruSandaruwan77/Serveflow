package lk.serveflow.tenancy.internal.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lk.serveflow.tenancy.internal.model.Tenant;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Tenants are a global table. No delete: tenants are suspended (ADR-12, BR-031). */
public interface TenantRepository extends Repository<Tenant, UUID> {

    <S extends Tenant> S save(S tenant);

    /** Saves and flushes, so a duplicate slug surfaces here as {@code DataIntegrityViolationException}. */
    <S extends Tenant> S saveAndFlush(S tenant);

    Optional<Tenant> findById(UUID id);

    Optional<Tenant> findBySlug(String slug);

    boolean existsBySlug(String slug);

    /** Which of {@code slugs} are already used. */
    @Query("select t.slug from Tenant t where t.slug in :slugs")
    List<String> findExistingSlugs(@Param("slugs") Collection<String> slugs);

    /**
     * Inserts a tenant unless the slug is taken, returning 1 if inserted and 0 if not.
     *
     * <p>A unique-constraint error would abort the whole PostgreSQL transaction (SQLSTATE 25P02),
     * so a registration could not retry another slug in the same transaction. {@code ON CONFLICT
     * (slug) DO NOTHING} lets the caller retry instead. Every NOT NULL column is set explicitly;
     * load the row with {@link #findById} afterwards.
     */
    @Modifying(flushAutomatically = true)
    @Query(value = """
        INSERT INTO tenants (id, name, slug, status, currency_code, timezone, created_at, updated_at)
        VALUES (:id, :name, :slug, :status, :currencyCode, :timezone, now(), now())
        ON CONFLICT (slug) DO NOTHING
        """, nativeQuery = true)
    int insertIfSlugFree(@Param("id") UUID id,
                         @Param("name") String name,
                         @Param("slug") String slug,
                         @Param("status") String status,
                         @Param("currencyCode") String currencyCode,
                         @Param("timezone") String timezone);
}
