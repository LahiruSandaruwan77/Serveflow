package lk.serveflow.menu.internal.repository;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One item of a branch's menu (FR-024, FR-025): the item, its category's name, and the branch's row if
 * there is one. {@code priceOverride} and {@code available} are {@code null} when the branch has no row
 * for the item; {@code priceOverride} is also {@code null} for a row without an override.
 */
public record BranchMenuRow(UUID itemId, String name, UUID categoryId, String categoryName, BigDecimal basePrice,
                            BigDecimal priceOverride, Boolean available, boolean active, String imageUrl) {

    /** No row counts as available (BR-006). */
    public boolean isAvailable() {
        return available == null || available;
    }

    /** The override when there is one, otherwise the base price. */
    public BigDecimal effectivePrice() {
        return priceOverride != null ? priceOverride : basePrice;
    }
}
