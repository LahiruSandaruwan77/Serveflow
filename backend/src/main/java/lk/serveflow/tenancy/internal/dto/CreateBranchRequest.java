package lk.serveflow.tenancy.internal.dto;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.shared.validation.TimeZoneId;

/**
 * {@code POST /api/v1/tenants/{tenantId}/branches} body (FR-012, FR-013, issue #16). Never carries a
 * tenant id: the tenant comes from the tenant context. Optional fields may be omitted or {@code null};
 * the timezone defaults to the tenant's (BR-017) and the rates to 0.
 */
public record CreateBranchRequest(
        @NotNull UUID restaurantId,
        @NotBlank @Size(max = 150) String name,
        @NotBlank @BranchCode String code,
        @Size(max = 300) String address,
        @Size(max = 30) String phone,
        @TimeZoneId String timezone,
        @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal serviceChargeRate,
        @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal taxRate) {

    /** The code is trimmed and upper-cased before validation, so {@code " kdy "} becomes {@code "KDY"}. */
    public CreateBranchRequest {
        code = code == null ? null : code.trim().toUpperCase(Locale.ROOT);
    }
}
