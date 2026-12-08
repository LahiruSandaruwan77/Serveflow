package lk.serveflow.menu.internal.dto;

import java.math.BigDecimal;
import java.util.Optional;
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
 * {@code PATCH …/items/{itemId}} body (FR-023, SRS 5.2 PATCH semantics). An absent field (Java
 * {@code null}) is unchanged. An explicit JSON {@code null} ({@code Optional.empty()}) clears
 * {@code description} and {@code imageUrl} and fails validation for every other field.
 */
public record UpdateItemRequest(
        @Schema(description = "Moves the item to another category of the same restaurant (BR-005)")
        Optional<@NotNull UUID> categoryId,
        @Schema(description = "Trimmed; at most 150 characters")
        Optional<@NotBlank @Size(max = MenuItem.NAME_MAX) String> name,
        @Schema(description = "null or blank clears it; at most 1000 characters")
        Optional<@Size(max = MenuItem.DESCRIPTION_MAX) String> description,
        @Schema(description = "0 or more, at most 2 decimals; existing orders keep their price (BR-009)")
        Optional<@NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal> basePrice,
        @Schema(description = "Only null (clears it) until image upload exists (issue 9)")
        Optional<String> imageUrl,
        @Schema(description = "0 or more; other items are not shifted")
        Optional<@NotNull @PositiveOrZero Integer> displayOrder,
        @Schema(description = "false deactivates the item; nothing is deleted (ADR-12)")
        Optional<@NotNull Boolean> isActive) {

    public UpdateItemRequest {
        name = name == null ? null : name.map(String::trim);
        description = description == null ? null : description.map(String::trim);
    }
}
