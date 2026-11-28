package lk.serveflow.tenancy.internal.dto;

import java.util.Optional;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.tenancy.internal.model.RestaurantStatus;

/**
 * {@code PATCH /api/v1/tenants/{tenantId}/restaurants/{restaurantId}} body (FR-011, issue #29). Every
 * field is optional; an absent field (Java {@code null}) stays as it is. An explicit JSON {@code null}
 * ({@code Optional.empty()}) clears {@code description} and fails validation for the other fields.
 */
public record UpdateRestaurantRequest(
        Optional<@NotBlank @Size(max = 150) String> name,
        @Schema(description = "null clears it")
        Optional<@Size(max = 2000) String> description,
        @Schema(description = "INACTIVE is refused while the restaurant has ACTIVE branches; nothing is deleted (ADR-12)")
        Optional<@NotNull RestaurantStatus> status) {
}
