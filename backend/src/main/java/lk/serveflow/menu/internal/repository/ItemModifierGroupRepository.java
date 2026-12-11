package lk.serveflow.menu.internal.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import lk.serveflow.menu.internal.model.ItemModifierGroup;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Modifier groups attached to menu items (FR-078). Tenant-owned (ADR-01): every query takes the tenant id
 * from the tenant context and the restaurant id from the request path, never from a request body.
 */
public interface ItemModifierGroupRepository extends Repository<ItemModifierGroup, UUID> {

    <S extends ItemModifierGroup> List<S> saveAll(Iterable<S> assignments);

    void flush();

    /**
     * Deletes every assignment row of the item in one bulk {@code DELETE}, run at once (not at the next
     * flush), so the new rows inserted afterwards never meet the old ones on
     * {@code uq_item_modifier_groups}. Only the assignment rows go; groups and order rows are untouched.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
        delete from ItemModifierGroup a
        where a.tenantId = :tenantId and a.restaurantId = :restaurantId and a.menuItemId = :itemId
        """)
    int deleteByItem(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId,
                     @Param("itemId") UUID itemId);

    /** The item's group ids in its order. */
    @Query("""
        select a.modifierGroupId from ItemModifierGroup a
        where a.tenantId = :tenantId and a.restaurantId = :restaurantId and a.menuItemId = :itemId
        order by a.displayOrder, a.modifierGroupId
        """)
    List<UUID> findGroupIds(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId,
                            @Param("itemId") UUID itemId);

    /**
     * The groups of all the given items in one query (NFR-011): by item, then the item's order. The
     * join also checks the restaurant, which {@code fk_item_modifier_groups_group} guarantees anyway.
     */
    @Query("""
        select new lk.serveflow.menu.internal.repository.AssignedGroup(a.menuItemId, g.id, g.name, g.active)
        from ItemModifierGroup a join ModifierGroup g on g.id = a.modifierGroupId and g.restaurantId = a.restaurantId
        where a.tenantId = :tenantId and a.restaurantId = :restaurantId and a.menuItemId in :itemIds
        order by a.menuItemId, a.displayOrder, g.id
        """)
    List<AssignedGroup> findGroupsOfItems(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId,
                                          @Param("itemIds") Collection<UUID> itemIds);

    /** Every item the group is attached to, active or not, by name ignoring case, then id. */
    @Query("""
        select new lk.serveflow.menu.internal.repository.ItemRef(i.id, i.name)
        from ItemModifierGroup a join MenuItem i on i.id = a.menuItemId and i.restaurantId = a.restaurantId
        where a.tenantId = :tenantId and a.restaurantId = :restaurantId and a.modifierGroupId = :groupId
        order by lower(i.name), i.id
        """)
    List<ItemRef> findItemsUsing(@Param("tenantId") UUID tenantId, @Param("restaurantId") UUID restaurantId,
                                 @Param("groupId") UUID groupId);
}
