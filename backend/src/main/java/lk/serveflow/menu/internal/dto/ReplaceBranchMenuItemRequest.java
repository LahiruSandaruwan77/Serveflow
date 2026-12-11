package lk.serveflow.menu.internal.dto;

import java.math.BigDecimal;
import java.util.Optional;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.valueextraction.Unwrapping;

/**
 * {@code PUT …/branches/{branchId}/menu-items/{itemId}} body (FR-024, FR-025): a full replacement of both
 * fields, so both keys are required. With the repository's Jackson setting
 * ({@code use-null-for-missing-reference-values}) a missing {@code priceOverride} key is Java {@code null}
 * and is rejected, while an explicit JSON {@code null} is {@code Optional.empty()} and means "use the base
 * price". A client that sends only {@code isAvailable} therefore can never clear a price by accident.
 * {@code isAvailable} is a boxed {@code Boolean}, so a missing key is {@code null} and rejected, never
 * {@code false}. The tenant, restaurant, branch and item come from the path, never from the body.
 */
public record ReplaceBranchMenuItemRequest(
        @Schema(description = "Required key. The branch price: 0 or more, at most 2 decimals and 10 integer digits "
            + "(numeric(12,2)), never rounded; null uses the item's base price. New orders only (BR-009).",
            example = "1600.00", nullable = true, requiredMode = Schema.RequiredMode.REQUIRED, type = "number")
        @NotNull(payload = Unwrapping.Skip.class, message = "is required; send null to use the base price")
        Optional<@DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal> priceOverride,
        @Schema(description = "Required. false marks the item sold out at this branch", example = "true",
            requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull Boolean isAvailable) {
}
