package lk.serveflow.menu.internal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import lk.serveflow.menu.internal.model.MenuItem;

/**
 * A menu item (FR-022, FR-023). {@code basePrice} always has two decimals, e.g. {@code 1450.00}.
 *
 * @param modifierGroups always empty until modifier groups exist (FR-078, issue 6)
 */
public record ItemResponse(
        UUID id,
        UUID categoryId,
        String name,
        String description,
        @Schema(type = "number", example = "1450.00") BigDecimal basePrice,
        String imageUrl,
        int displayOrder,
        boolean isActive,
        Instant updatedAt,
        @ArraySchema(arraySchema = @Schema(description = "Always empty for now (filled by FR-078)"))
        List<Object> modifierGroups) {

    public ItemResponse {
        modifierGroups = List.copyOf(modifierGroups);
    }

    public static ItemResponse of(MenuItem item) {
        return new ItemResponse(item.getId(), item.getCategoryId(), item.getName(), item.getDescription(),
            item.getBasePrice(), item.getImageUrl(), item.getDisplayOrder(), item.isActive(), item.getUpdatedAt(),
            List.of());
    }
}
