package lk.serveflow.menu.internal.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lk.serveflow.shared.persistence.BaseEntity;
import org.hibernate.annotations.DynamicUpdate;

/**
 * An option of a modifier group ({@code modifier_options}, FR-077), e.g. "Large" for 250.00 more.
 * Tenant-owned. The table has no restaurant column: an option's restaurant is its group's, and
 * {@code fk_modifier_options_group} on {@code (tenant_id, modifier_group_id)} keeps the group in the same
 * tenant. The group never changes: an option belongs to one group for its whole life. Never deleted:
 * deactivated instead (ADR-12). The table has no timestamps.
 *
 * <p>{@link DynamicUpdate}: a rename never writes back a {@code display_order} that a concurrent reorder
 * has just changed.
 */
@Entity
@Table(name = "modifier_options")
@DynamicUpdate
public class ModifierOption extends BaseEntity {

    /** {@code modifier_options.name} is {@code varchar(100)}. */
    public static final int NAME_MAX = 100;
    /** {@code modifier_options.additional_price} is {@code numeric(12,2)} (ADR-06). */
    public static final int PRICE_SCALE = 2;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "modifier_group_id", nullable = false, updatable = false)
    private UUID groupId;

    @Column(name = "name", nullable = false, length = NAME_MAX)
    private String name;

    @Column(name = "additional_price", nullable = false, precision = 12, scale = PRICE_SCALE)
    private BigDecimal additionalPrice;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected ModifierOption() {
    }

    public ModifierOption(UUID tenantId, UUID groupId, String name, BigDecimal additionalPrice, int displayOrder) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.groupId = Objects.requireNonNull(groupId, "groupId");
        setName(name);
        setAdditionalPrice(additionalPrice);
        this.displayOrder = displayOrder;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getGroupId() {
        return groupId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public BigDecimal getAdditionalPrice() {
        return additionalPrice;
    }

    /**
     * Stored with scale 2, so it is returned as {@code 250.00}. Never rounds: the API rejects more than
     * two decimals first (ADR-06).
     *
     * @throws ArithmeticException if {@code additionalPrice} has more than two significant decimals
     */
    public void setAdditionalPrice(BigDecimal additionalPrice) {
        this.additionalPrice = Objects.requireNonNull(additionalPrice, "additionalPrice")
            .setScale(PRICE_SCALE, RoundingMode.UNNECESSARY);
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
}
