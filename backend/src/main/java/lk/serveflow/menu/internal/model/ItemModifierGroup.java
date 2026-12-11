package lk.serveflow.menu.internal.model;

import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lk.serveflow.shared.persistence.BaseEntity;
import org.hibernate.annotations.DynamicUpdate;

/**
 * A modifier group attached to a menu item ({@code item_modifier_groups}, FR-078, BR-005). The
 * restaurant is stored on the row, and {@code fk_item_modifier_groups_item} and
 * {@code fk_item_modifier_groups_group} reference the item and the group through
 * {@code (restaurant_id, id)}, so the database refuses an item and a group of different restaurants;
 * {@code uq_item_modifier_groups} refuses the same group twice on one item. {@code displayOrder} is the
 * group's position on this item (decision D2).
 *
 * <p>Rows are never updated: replacing an item's groups deletes its rows and inserts new ones. Deleting
 * an assignment row is not deleting business data (ADR-12): order rows keep their own snapshot and group
 * id (BR-009, BR-030).
 */
@Entity
@Table(name = "item_modifier_groups")
@DynamicUpdate
public class ItemModifierGroup extends BaseEntity {

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "restaurant_id", nullable = false, updatable = false)
    private UUID restaurantId;

    @Column(name = "menu_item_id", nullable = false, updatable = false)
    private UUID menuItemId;

    @Column(name = "modifier_group_id", nullable = false, updatable = false)
    private UUID modifierGroupId;

    @Column(name = "display_order", nullable = false, updatable = false)
    private int displayOrder;

    protected ItemModifierGroup() {
    }

    public ItemModifierGroup(UUID tenantId, UUID restaurantId, UUID menuItemId, UUID modifierGroupId,
                             int displayOrder) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId");
        this.menuItemId = Objects.requireNonNull(menuItemId, "menuItemId");
        this.modifierGroupId = Objects.requireNonNull(modifierGroupId, "modifierGroupId");
        this.displayOrder = displayOrder;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getRestaurantId() {
        return restaurantId;
    }

    public UUID getMenuItemId() {
        return menuItemId;
    }

    public UUID getModifierGroupId() {
        return modifierGroupId;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }
}
