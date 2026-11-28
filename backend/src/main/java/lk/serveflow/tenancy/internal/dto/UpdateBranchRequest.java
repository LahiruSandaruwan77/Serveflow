package lk.serveflow.tenancy.internal.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.shared.validation.TimeZoneId;
import lk.serveflow.tenancy.internal.model.BranchStatus;

/**
 * {@code PATCH /api/v1/tenants/{tenantId}/branches/{branchId}} body (FR-012, FR-013, FR-073, issue #29).
 * Every field is optional. Each component has three states (see {@code use-null-for-missing-reference-values}
 * in {@code application.yml}):
 *
 * <ul>
 *   <li>Java {@code null}: the field was absent, so the value stays as it is;</li>
 *   <li>{@code Optional.empty()}: the field was JSON {@code null}. Clears {@code address}, {@code phone}
 *       and {@code email}; fails validation for every other field;</li>
 *   <li>a present value: the new value.</li>
 * </ul>
 *
 * <p>The restaurant of a branch cannot change, so {@code restaurantId} is not a field and is rejected
 * like any unknown field. The tenant comes from the tenant context, never from the body.
 */
public record UpdateBranchRequest(
        @Schema(description = "OWNER only")
        Optional<@NotBlank @Size(max = 150) String> name,
        @Schema(description = "OWNER only. Trimmed and upper-cased; unique in the tenant")
        Optional<@NotBlank @BranchCode String> code,
        @Schema(description = "OWNER only. null clears it")
        Optional<@Size(max = 300) String> address,
        @Schema(description = "OWNER only. null clears it")
        Optional<@Size(max = 30) String> phone,
        @Schema(description = "OWNER only. Stored trimmed and lower-cased; null clears it")
        Optional<@Email @Size(max = 254) String> email,
        @Schema(description = "OWNER only. IANA zone id, e.g. Asia/Colombo")
        Optional<@NotNull @TimeZoneId String> timezone,
        @Schema(description = "OWNER only. INACTIVE is refused while the branch has open orders")
        Optional<@NotNull BranchStatus> status,
        @Schema(description = "OWNER or MANAGER. Fraction, e.g. 0.1000 = 10%. Applies to later orders only (BR-027)")
        Optional<@NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal> serviceChargeRate,
        @Schema(description = "OWNER or MANAGER. Fraction, e.g. 0.1800 = 18%. Applies to later orders only (BR-027)")
        Optional<@NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal> taxRate,
        @Schema(description = "OWNER or MANAGER")
        Optional<@NotNull Boolean> qrOrderingEnabled,
        @Schema(description = "OWNER or MANAGER")
        Optional<@NotNull Boolean> qrAutoAccept) {

    /** The code is trimmed and upper-cased, and the email trimmed, before validation, as on create. */
    public UpdateBranchRequest {
        code = code == null ? null : code.map(value -> value.trim().toUpperCase(Locale.ROOT));
        email = email == null ? null : email.map(String::trim);
    }

    /** The fields in this request that only an OWNER may change (SRS 2.5), in declaration order. */
    public List<String> ownerOnlyFields() {
        List<String> fields = new ArrayList<>();
        addIfSent(fields, "name", name);
        addIfSent(fields, "code", code);
        addIfSent(fields, "address", address);
        addIfSent(fields, "phone", phone);
        addIfSent(fields, "email", email);
        addIfSent(fields, "timezone", timezone);
        addIfSent(fields, "status", status);
        return fields;
    }

    private static void addIfSent(List<String> fields, String field, Optional<?> value) {
        if (value != null) {
            fields.add(field);
        }
    }
}
