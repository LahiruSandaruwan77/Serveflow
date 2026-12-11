package lk.serveflow.menu.internal.dto;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lk.serveflow.menu.internal.repository.BranchMenuRow;

/**
 * One item of a branch's menu (FR-024, FR-025). Prices always have two decimals, e.g. {@code 1600.00}.
 * Without a branch row the item is available at its base price (BR-006).
 */
public record BranchMenuItemResponse(
        UUID itemId,
        String name,
        UUID categoryId,
        String categoryName,
        @Schema(type = "number", example = "1450.00", description = "The item's restaurant-wide price")
        BigDecimal basePrice,
        @Schema(type = "number", example = "1600.00", nullable = true,
            description = "This branch's price, or null when the branch uses the base price")
        BigDecimal priceOverride,
        @Schema(type = "number", example = "1600.00", description = "priceOverride when present, otherwise basePrice")
        BigDecimal effectivePrice,
        @Schema(description = "false while the item is sold out at this branch; true when the branch has no row")
        boolean isAvailable,
        @Schema(description = "The item's own isActive, the same at every branch")
        boolean isActive,
        String imageUrl) {

    public static BranchMenuItemResponse of(BranchMenuRow row) {
        return new BranchMenuItemResponse(row.itemId(), row.name(), row.categoryId(), row.categoryName(),
            row.basePrice(), row.priceOverride(), row.effectivePrice(), row.isAvailable(), row.active(),
            row.imageUrl());
    }
}
