package lk.serveflow.menu.internal.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lk.serveflow.shared.persistence.BaseEntity;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * A menu category of a restaurant ({@code menu_categories}, FR-020, FR-021, BR-005). Tenant-owned; the
 * tenant and restaurant ids are plain UUIDs of the tenancy module's rows and never change. Never
 * deleted: deactivated instead (ADR-12).
 *
 * <p>{@link DynamicUpdate}: an UPDATE writes only the changed columns, so a rename never writes back a
 * {@code display_order} that a concurrent reorder has just changed.
 */
@Entity
@Table(name = "menu_categories")
@DynamicUpdate
public class MenuCategory extends BaseEntity {

    /** {@code menu_categories.name} is {@code varchar(100)}. */
    public static final int NAME_MAX = 100;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "restaurant_id", nullable = false, updatable = false)
    private UUID restaurantId;

    @Column(name = "name", nullable = false, length = NAME_MAX)
    private String name;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MenuCategory() {
    }

    public MenuCategory(UUID tenantId, UUID restaurantId, String name, int displayOrder) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId");
        setName(name);
        this.displayOrder = displayOrder;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getRestaurantId() {
        return restaurantId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
