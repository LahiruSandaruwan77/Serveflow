package lk.serveflow.menu.internal.dto;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import lk.serveflow.menu.internal.model.ModifierOption;

/** An option of a modifier group (FR-077). {@code additionalPrice} always has two decimals, e.g. {@code 250.00}. */
public record ModifierOptionResponse(
        UUID id,
        String name,
        @Schema(type = "number", example = "250.00") BigDecimal additionalPrice,
        int displayOrder,
        boolean isActive) {

    public static ModifierOptionResponse of(ModifierOption option) {
        return new ModifierOptionResponse(option.getId(), option.getName(), option.getAdditionalPrice(),
            option.getDisplayOrder(), option.isActive());
    }
}
