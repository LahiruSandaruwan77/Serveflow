package lk.serveflow.tenancy.internal.dto;

import java.math.BigDecimal;
import java.util.Locale;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.shared.validation.CurrencyCode;
import lk.serveflow.shared.validation.MaxUtf8Bytes;
import lk.serveflow.shared.validation.TimeZoneId;

/**
 * {@code POST /api/v1/auth/register} body (FR-009, UC-01, issue #14). Optional fields may be
 * omitted or {@code null}; defaults are applied by the service.
 */
public record RegisterBusinessRequest(
        @NotNull @Valid Owner owner,
        @NotNull @Valid Business business,
        @NotNull @Valid RestaurantDetails restaurant,
        @NotNull @Valid BranchDetails branch) {

    public record Owner(
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Email @Size(max = 254) String email,
            // NFR-002: 8+ characters; BCrypt reads at most 72 bytes.
            @NotNull @Size(min = 8, message = "must be at least 8 characters") @MaxUtf8Bytes(72) String password,
            @Size(max = 30) String phone) {

        /** Trimmed before validation, so a pasted address with stray spaces is accepted. */
        public Owner {
            email = email == null ? null : email.trim();
        }

        @Override
        public String toString() {
            return "Owner[fullName=" + fullName + ", email=" + email + ", password=[REDACTED], phone=" + phone + "]";
        }
    }

    /** Becomes the tenant (FR-010). */
    public record Business(
            @NotBlank @Size(max = 150) String name,
            @CurrencyCode String currencyCode,
            @TimeZoneId String timezone) {

        /** Currency is trimmed and upper-cased before validation, so {@code "lkr"} becomes {@code "LKR"}. */
        public Business {
            currencyCode = currencyCode == null ? null : currencyCode.trim().toUpperCase(Locale.ROOT);
        }
    }

    public record RestaurantDetails(
            @NotBlank @Size(max = 150) String name,
            @Size(max = 2000) String description) {
    }

    /** The branch timezone is always the tenant timezone at registration (BR-017). */
    public record BranchDetails(
            @NotBlank @Size(max = 150) String name,
            @NotBlank @BranchCode String code,
            @Size(max = 300) String address,
            @Size(max = 30) String phone,
            @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal serviceChargeRate,
            @DecimalMin("0") @DecimalMax("1") @Digits(integer = 1, fraction = 4) BigDecimal taxRate) {
    }
}
