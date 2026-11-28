package lk.serveflow.tenancy.internal.dto;

import java.util.Locale;
import java.util.Optional;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.shared.validation.CurrencyCode;
import lk.serveflow.shared.validation.TimeZoneId;

/**
 * {@code PATCH /api/v1/tenants/{tenantId}} body (FR-072, issue #29). Every field is optional; an absent
 * field (Java {@code null}) stays as it is. None of them can be cleared, so an explicit JSON
 * {@code null} ({@code Optional.empty()}) fails validation. The slug is not a field: it never changes.
 */
public record UpdateTenantRequest(
        Optional<@NotBlank @Size(max = 150) String> name,
        @Schema(description = "IANA zone id. Only the default for new branches; existing branches keep theirs (BR-017)")
        Optional<@NotNull @TimeZoneId String> timezone,
        @Schema(description = "ISO 4217 code, trimmed and upper-cased. Refused with CURRENCY_LOCKED once the tenant has orders")
        Optional<@NotNull @CurrencyCode String> currencyCode) {

    /** The currency is trimmed and upper-cased before validation, as at registration. */
    public UpdateTenantRequest {
        currencyCode = currencyCode == null ? null : currencyCode.map(value -> value.trim().toUpperCase(Locale.ROOT));
    }
}
