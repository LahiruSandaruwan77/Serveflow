package lk.serveflow.menu.internal.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * {@code PUT …/branches/{branchId}/menu-items/{itemId}/availability} body (FR-024): the "sold out" toggle.
 * Boxed, so a missing key is {@code null} and rejected rather than read as {@code false}. Never touches
 * the price.
 */
public record UpdateAvailabilityRequest(
        @Schema(description = "Required. false marks the item sold out at this branch until someone sets it "
            + "back to true (decision D1)", example = "false", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull Boolean isAvailable) {
}
