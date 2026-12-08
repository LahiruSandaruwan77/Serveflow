package lk.serveflow.menu.internal.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import lk.serveflow.menu.internal.model.MenuCategory;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Menu categories (FR-020, FR-021). Tenant-owned (ADR-01): every finder takes the tenant id from the
 * resolved tenant context and the restaurant id from the request path, after
 * {@code TenantAccess.requireRestaurant}; never from a request body. No delete (ADR-12).
 */
public interface MenuCategoryRepository extends Repository<MenuCategory, UUID> {

    <S extends MenuCategory> S save(S category);

    /** Saves and flushes, so {@code updated_at} is set on the entity before it is returned. */
    <S extends MenuCategory> S saveAndFlush(S category);

    Optional<MenuCategory> findByTenantIdAndRestaurantIdAndId(UUID tenantId, UUID restaurantId, UUID id);

    /** {@code SELECT … FOR UPDATE} of one category, for an edit. Needs a transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select c from MenuCategory c
        where c.tenantId = :tenantId and c.restaurantId = :restaurantId and c.id = :id
        """)
    Optional<MenuCategory> findForUpdate(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId,
                                         @Param("id") UUID id);

    /** Whether the category belongs to this restaurant of the tenant (BR-005). */
    boolean existsByTenantIdAndRestaurantIdAndId(UUID tenantId, UUID restaurantId, UUID id);

    /** Every category of the restaurant, inactive ones included, in menu order. */
    @Query("""
        select c from MenuCategory c
        where c.tenantId = :tenantId and c.restaurantId = :restaurantId
        order by c.displayOrder, lower(c.name), c.id
        """)
    List<MenuCategory> findAllOrdered(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId);

    /** The highest {@code display_order} in the restaurant, or 0 when it has no categories. */
    @Query("""
        select coalesce(max(c.displayOrder), 0) from MenuCategory c
        where c.tenantId = :tenantId and c.restaurantId = :restaurantId
        """)
    int maxDisplayOrder(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId);

    /**
     * Locks every category row of the restaurant ({@code FOR UPDATE}, ordered by id so two requests take
     * the locks in the same order and cannot deadlock) and returns their ids. Taken before a reorder,
     * so two reorders run one after the other (FR-021). Needs a transaction.
     */
    @Query(value = """
        select c.id from menu_categories c
        where c.tenant_id = :tenantId and c.restaurant_id = :restaurantId
        order by c.id
        for update
        """, nativeQuery = true)
    List<UUID> lockIds(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId);
}
