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
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * A menu item of a restaurant ({@code menu_items}, FR-022, FR-023, BR-005). Tenant-owned; the tenant and
 * restaurant ids never change. The category is held by id: {@code fk_menu_items_category} on
 * {@code (restaurant_id, category_id)} makes the database reject a category of another restaurant.
 * Never deleted: deactivated instead (ADR-12, BR-016).
 *
 * <p>{@link DynamicUpdate}, as for {@link MenuCategory}: an UPDATE writes only the changed columns.
 */
@Entity
@Table(name = "menu_items")
@DynamicUpdate
public class MenuItem extends BaseEntity {

    /** {@code menu_items.name} is {@code varchar(150)}. */
    public static final int NAME_MAX = 150;
    /** {@code menu_items.description} is {@code text}; the API caps it here. */
    public static final int DESCRIPTION_MAX = 1000;
    /** {@code menu_items.base_price} is {@code numeric(12,2)} (ADR-06). */
    public static final int PRICE_SCALE = 2;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "restaurant_id", nullable = false, updatable = false)
    private UUID restaurantId;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "name", nullable = false, length = NAME_MAX)
    private String name;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "base_price", nullable = false, precision = 12, scale = PRICE_SCALE)
    private BigDecimal basePrice;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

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

    protected MenuItem() {
    }

    public MenuItem(UUID tenantId, UUID restaurantId, UUID categoryId, String name, BigDecimal basePrice,
                    int displayOrder) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId");
        setCategoryId(categoryId);
        setName(name);
        setBasePrice(basePrice);
        this.displayOrder = displayOrder;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getRestaurantId() {
        return restaurantId;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(UUID categoryId) {
        this.categoryId = Objects.requireNonNull(categoryId, "categoryId");
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    /**
     * Stored with scale 2, so it is returned as {@code 1450.00} before and after a reload. Never rounds:
     * a value with more than two decimals is a programming error here, because the API rejects it
     * first (ADR-06).
     *
     * @throws ArithmeticException if {@code basePrice} has more than two significant decimals
     */
    public void setBasePrice(BigDecimal basePrice) {
        this.basePrice = Objects.requireNonNull(basePrice, "basePrice").setScale(PRICE_SCALE, RoundingMode.UNNECESSARY);
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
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
