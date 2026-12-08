package lk.serveflow.menu.internal.dto;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lk.serveflow.menu.internal.model.MenuItem;

/**
 * {@code POST …/items} body (FR-022). The restaurant and tenant come from the path, never the body.
 * {@code basePrice} is never rounded: more than two decimals is rejected (ADR-06).
 */
public record CreateItemRequest(
        @Schema(description = "A category of the same restaurant (BR-005)")
        @NotNull UUID categoryId,
        @Schema(description = "Trimmed; at most 150 characters", example = "Classic Smash")
        @NotBlank @Size(max = MenuItem.NAME_MAX) String name,
        @Schema(description = "Optional; trimmed, blank is stored as none; at most 1000 characters")
        @Size(max = MenuItem.DESCRIPTION_MAX) String description,
        @Schema(description = "0 or more, at most 2 decimals and 10 integer digits (numeric(12,2))", example = "1450.00")
        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal basePrice,
        @Schema(description = "Only null until image upload exists (issue 9); any other value is INVALID_IMAGE_URL")
        String imageUrl,
        @Schema(description = "Optional, 0 or more; default: the end of the category")
        @PositiveOrZero Integer displayOrder,
        @Schema(description = "Optional, default true")
        Boolean isActive) {

    public CreateItemRequest {
        name = name == null ? null : name.trim();
        description = description == null ? null : description.trim();
    }
}
