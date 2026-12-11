package lk.serveflow.menu.internal.dto;

import java.math.BigDecimal;
import java.util.Optional;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.menu.internal.model.ModifierOption;

/**
 * {@code PATCH …/modifier-groups/{groupId}/options/{optionId}} body (FR-077, SRS 5.2 PATCH semantics). An
 * absent field is unchanged; an explicit JSON {@code null} fails validation for every field. There is no
 * group field: an option never moves to another group.
 */
public record UpdateModifierOptionRequest(
        @Schema(description = "Trimmed; at most 100 characters")
        Optional<@NotBlank @Size(max = ModifierOption.NAME_MAX) String> name,
        @Schema(description = "0 or more, at most 2 decimals; applies to new orders only (BR-009)")
        Optional<@NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal> additionalPrice,
        @Schema(description = "false deactivates the option, unless the group would then have fewer active "
            + "options than its minSelections")
        Optional<@NotNull Boolean> isActive) {

    public UpdateModifierOptionRequest {
        name = name == null ? null : name.map(String::trim);
    }
}
