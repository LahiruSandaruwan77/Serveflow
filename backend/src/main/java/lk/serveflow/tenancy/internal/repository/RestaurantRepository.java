package lk.serveflow.tenancy.internal.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import lk.serveflow.tenancy.internal.model.Restaurant;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Tenant-owned (ADR-01): every finder takes the tenant id from the resolved tenant context,
 * never from request input. No delete (ADR-12).
 */
public interface RestaurantRepository extends Repository<Restaurant, UUID> {

    <S extends Restaurant> S save(S restaurant);

    Optional<Restaurant> findByTenantIdAndId(UUID tenantId, UUID id);

    boolean existsByTenantIdAndId(UUID tenantId, UUID id);

    List<Restaurant> findAllByTenantId(UUID tenantId);

    /** Every restaurant of the tenant, ordered by name for display. */
    @Query("select r from Restaurant r where r.tenantId = :tenantId order by lower(r.name), r.id")
    List<Restaurant> findAllByTenantIdOrdered(@Param("tenantId") UUID tenantId);
}
