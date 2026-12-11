package lk.serveflow.menu.internal.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lk.serveflow.menu.internal.model.ModifierGroup;

/**
 * {@code POST …/modifier-groups} body (FR-076, FR-077): a group with its options in one request. The
 * restaurant and tenant come from the path; {@code restaurantId} or {@code tenantId} in the body are
 * unknown fields and rejected. The order of {@code options} becomes their {@code displayOrder} 1..n.
 * {@code minSelections <= maxSelections} is checked by the service (the error is on {@code maxSelections}).
 */
public record CreateModifierGroupRequest(
        @Schema(description = "Trimmed; at most 100 characters", example = "Size")
        @NotBlank @Size(max = ModifierGroup.NAME_MAX) String name,
        @Schema(description = "0 or more; at most maxSelections and at most the number of active options", example = "1")
        @NotNull @PositiveOrZero Integer minSelections,
        @Schema(description = "1 or more, at least minSelections", example = "1")
        @NotNull @Min(1) Integer maxSelections,
        @Schema(description = "Optional, default true")
        Boolean isActive,
        @ArraySchema(arraySchema = @Schema(description = "The options in display order; may be empty only when "
            + "minSelections is 0; at most 100"))
        @NotNull @Size(max = MAX_OPTIONS) List<@NotNull @Valid CreateModifierOptionRequest> options) {

    /** The most options one create request may carry. */
    public static final int MAX_OPTIONS = 100;

    public CreateModifierGroupRequest {
        name = name == null ? null : name.trim();
    }
}
