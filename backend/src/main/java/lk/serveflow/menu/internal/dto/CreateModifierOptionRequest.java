package lk.serveflow.menu.internal.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lk.serveflow.menu.internal.model.ModifierOption;

/**
 * A new option (FR-077): an element of {@code options} when creating a group, and the body of
 * {@code POST …/modifier-groups/{groupId}/options}. The group comes from the path (or the group being
 * created), never from this body. {@code additionalPrice} is never rounded (ADR-06).
 */
public record CreateModifierOptionRequest(
        @Schema(description = "Trimmed; at most 100 characters", example = "Large")
        @NotBlank @Size(max = ModifierOption.NAME_MAX) String name,
        @Schema(description = "Optional, default 0; 0 or more, at most 2 decimals and 10 integer digits "
            + "(numeric(12,2))", example = "250.00")
        @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal additionalPrice,
        @Schema(description = "Optional, default true")
        Boolean isActive) {

    public CreateModifierOptionRequest {
        name = name == null ? null : name.trim();
    }

    /** The price, 0 when absent. */
    public BigDecimal priceOrZero() {
        return additionalPrice == null ? BigDecimal.ZERO : additionalPrice;
    }

    /** Whether the option starts active (default {@code true}). */
    public boolean activeOrDefault() {
        return isActive == null || isActive;
    }
}
