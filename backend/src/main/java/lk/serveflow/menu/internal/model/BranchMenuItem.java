package lk.serveflow.menu.internal.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lk.serveflow.shared.persistence.BaseEntity;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * A branch's price override and availability for one menu item ({@code branch_menu_items}, FR-024,
 * FR-025, BR-006). Tenant-owned; tenant, restaurant, branch and item never change. The branch and the
 * item are held by id, and {@code fk_branch_menu_items_branch} and {@code fk_branch_menu_items_item}
 * reference both through {@code (restaurant_id, id)}, so the database refuses a branch and an item of
 * different restaurants; {@code uq_branch_menu_items} allows one row per branch and item.
 *
 * <p>No row means the item is available at its base price (BR-006); a row with a {@code null}
 * {@code priceOverride} uses the base price too. Rows are never deleted (ADR-12): clearing an override
 * keeps the row. The table has no {@code created_at}.
 *
 * <p>{@link DynamicUpdate}: an UPDATE writes only the changed columns, and Hibernate issues none, and so
 * leaves {@code updated_at} alone, when nothing changed.
 */
@Entity
@Table(name = "branch_menu_items")
@DynamicUpdate
public class BranchMenuItem extends BaseEntity {

    /** {@code branch_menu_items.price_override} is {@code numeric(12,2)} (ADR-06). */
    public static final int PRICE_SCALE = 2;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "restaurant_id", nullable = false, updatable = false)
    private UUID restaurantId;

    @Column(name = "branch_id", nullable = false, updatable = false)
    private UUID branchId;

    @Column(name = "menu_item_id", nullable = false, updatable = false)
    private UUID menuItemId;

    @Column(name = "price_override", precision = 12, scale = PRICE_SCALE)
    private BigDecimal priceOverride;

    @Column(name = "is_available", nullable = false)
    private boolean available = true;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected BranchMenuItem() {
    }

    /** A row with the defaults: available, no override. */
    public BranchMenuItem(UUID tenantId, UUID restaurantId, UUID branchId, UUID menuItemId) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId");
        this.branchId = Objects.requireNonNull(branchId, "branchId");
        this.menuItemId = Objects.requireNonNull(menuItemId, "menuItemId");
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getRestaurantId() {
        return restaurantId;
    }

    public UUID getBranchId() {
        return branchId;
    }

    public UUID getMenuItemId() {
        return menuItemId;
    }

    /** The branch price, or {@code null} for the item's base price. Scale 2 when present. */
    public BigDecimal getPriceOverride() {
        return priceOverride;
    }

    /**
     * Stored with scale 2, so it is returned as {@code 1600.00} before and after a reload. Never rounds
     * (ADR-06): the API rejects more than two decimals first.
     *
     * @param priceOverride {@code null} clears the override
     * @throws ArithmeticException if it has more than two significant decimals
     */
    public void setPriceOverride(BigDecimal priceOverride) {
        this.priceOverride = priceOverride == null ? null
            : priceOverride.setScale(PRICE_SCALE, RoundingMode.UNNECESSARY);
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
