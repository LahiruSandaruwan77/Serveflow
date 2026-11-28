package lk.serveflow.tenancy.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * {@code POST /api/v1/tenants/{tenantId}/restaurants} body (FR-011, issue #29). The restaurant belongs to
 * the tenant in the tenant context; the body never carries a tenant id. {@code description} may be
 * omitted, {@code null} or blank.
 */
public record CreateRestaurantRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 2000) String description) {
}
