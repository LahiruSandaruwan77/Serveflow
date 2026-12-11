package lk.serveflow.menu.internal.repository;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import lk.serveflow.menu.internal.model.MenuItem;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Menu items (FR-022, FR-023). Tenant-owned (ADR-01): every finder takes the tenant id from the
 * resolved tenant context and the restaurant id from the request path, never from a request body. No
 * delete (ADR-12, BR-016). The paged list is {@link MenuItemSearch#search}.
 */
public interface MenuItemRepository extends Repository<MenuItem, UUID>, MenuItemSearch {

    <S extends MenuItem> S save(S item);

    /**
     * Saves and flushes: {@code updated_at} is set on the entity, and a category of another restaurant
     * surfaces here as a {@code DataIntegrityViolationException} on {@code fk_menu_items_category}.
     */
    <S extends MenuItem> S saveAndFlush(S item);

    Optional<MenuItem> findByTenantIdAndRestaurantIdAndId(UUID tenantId, UUID restaurantId, UUID id);

    boolean existsByTenantIdAndRestaurantIdAndId(UUID tenantId, UUID restaurantId, UUID id);

    /** {@code SELECT … FOR UPDATE} of one item, so the old price in a price audit is exact. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select i from MenuItem i
        where i.tenantId = :tenantId and i.restaurantId = :restaurantId and i.id = :id
        """)
    Optional<MenuItem> findForUpdate(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId,
                                     @Param("id") UUID id);

    /** The highest {@code display_order} in the category, or 0 when it has no items. */
    @Query("""
        select coalesce(max(i.displayOrder), 0) from MenuItem i
        where i.tenantId = :tenantId and i.restaurantId = :restaurantId and i.categoryId = :categoryId
        """)
    int maxDisplayOrder(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId,
                        @Param("categoryId") UUID categoryId);
}
