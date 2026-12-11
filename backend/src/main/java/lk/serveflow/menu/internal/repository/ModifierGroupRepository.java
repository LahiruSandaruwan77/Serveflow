package lk.serveflow.menu.internal.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import lk.serveflow.menu.internal.model.ModifierGroup;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Modifier groups (FR-076). Tenant-owned (ADR-01): every finder takes the tenant id from the resolved
 * tenant context and the restaurant id from the request path, after {@code TenantAccess.requireRestaurant};
 * never from a request body. No delete (ADR-12).
 */
public interface ModifierGroupRepository extends Repository<ModifierGroup, UUID> {

    /** Saves and flushes, so {@code updated_at} is set on the entity before it is returned. */
    <S extends ModifierGroup> S saveAndFlush(S group);

    Optional<ModifierGroup> findByTenantIdAndRestaurantIdAndId(UUID tenantId, UUID restaurantId, UUID id);

    /**
     * {@code SELECT … FOR UPDATE} of one group. Every change to a group or to one of its options takes
     * this lock first, so the "enough active options" rule is checked against a stable count. Needs a
     * transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select g from ModifierGroup g
        where g.tenantId = :tenantId and g.restaurantId = :restaurantId and g.id = :id
        """)
    Optional<ModifierGroup> findForUpdate(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId,
                                          @Param("id") UUID id);

    /** Every group of the restaurant, inactive ones included, by name ignoring case, then id (D2). */
    @Query("""
        select g from ModifierGroup g
        where g.tenantId = :tenantId and g.restaurantId = :restaurantId
        order by lower(g.name), g.id
        """)
    List<ModifierGroup> findAllOrdered(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId);

    /** Those of {@code ids} that are groups of this restaurant of the tenant (BR-005). */
    @Query("""
        select g.id from ModifierGroup g
        where g.tenantId = :tenantId and g.restaurantId = :restaurantId and g.id in :ids
        """)
    List<UUID> findExistingIds(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId,
                               @Param("ids") Collection<UUID> ids);
}
