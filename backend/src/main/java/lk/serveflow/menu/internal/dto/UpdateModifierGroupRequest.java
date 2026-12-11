package lk.serveflow.menu.internal.dto;

import java.util.Optional;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lk.serveflow.menu.internal.model.ModifierGroup;

/**
 * {@code PATCH …/modifier-groups/{groupId}} body (FR-076, SRS 5.2 PATCH semantics). An absent field (Java
 * {@code null}) is unchanged; no field can be cleared, so an explicit JSON {@code null}
 * ({@code Optional.empty()}) fails validation. Options are changed through their own endpoints.
 */
public record UpdateModifierGroupRequest(
        @Schema(description = "Trimmed; at most 100 characters")
        Optional<@NotBlank @Size(max = ModifierGroup.NAME_MAX) String> name,
        @Schema(description = "0 or more; the resulting pair must have min <= max, and the group needs at least "
            + "this many active options")
        Optional<@NotNull @PositiveOrZero Integer> minSelections,
        @Schema(description = "1 or more; the resulting pair must have min <= max")
        Optional<@NotNull @Min(1) Integer> maxSelections,
        @Schema(description = "false deactivates the group; nothing is deleted (ADR-12)")
        Optional<@NotNull Boolean> isActive) {

    public UpdateModifierGroupRequest {
        name = name == null ? null : name.map(String::trim);
    }
}
