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
 * A modifier group of a restaurant ({@code modifier_groups}, FR-076, BR-005), e.g. "Size" with min 1 and
 * max 1. Tenant-owned; the tenant and restaurant ids never change. {@code ck_modifier_groups_selections}
 * holds {@code 0 <= min <= max} and {@code max >= 1}; the API checks the same first. Groups have no order
 * of their own: their order is per item ({@code item_modifier_groups.display_order}, decision D2). Never
 * deleted: deactivated instead (ADR-12).
 *
 * <p>{@link DynamicUpdate}: an UPDATE writes only the changed columns.
 */
@Entity
@Table(name = "modifier_groups")
@DynamicUpdate
public class ModifierGroup extends BaseEntity {

    /** {@code modifier_groups.name} is {@code varchar(100)}. */
    public static final int NAME_MAX = 100;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "restaurant_id", nullable = false, updatable = false)
    private UUID restaurantId;

    @Column(name = "name", nullable = false, length = NAME_MAX)
    private String name;

    @Column(name = "min_selections", nullable = false)
    private int minSelections;

    @Column(name = "max_selections", nullable = false)
    private int maxSelections;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ModifierGroup() {
    }

    public ModifierGroup(UUID tenantId, UUID restaurantId, String name, int minSelections, int maxSelections) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId");
        setName(name);
        this.minSelections = minSelections;
        this.maxSelections = maxSelections;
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

    public int getMinSelections() {
        return minSelections;
    }

    public void setMinSelections(int minSelections) {
        this.minSelections = minSelections;
    }

    public int getMaxSelections() {
        return maxSelections;
    }

    public void setMaxSelections(int maxSelections) {
        this.maxSelections = maxSelections;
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
