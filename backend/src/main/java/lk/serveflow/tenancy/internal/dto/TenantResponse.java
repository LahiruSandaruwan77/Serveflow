package lk.serveflow.tenancy.internal.dto;

import java.util.UUID;

import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.model.TenantStatus;

/**
 * A tenant as returned by {@code GET/PATCH /api/v1/tenants/{tenantId}} (FR-010, FR-072, issue #29).
 *
 * @param currencyLocked {@code true} once the tenant has orders; the currency can then no longer change
 */
public record TenantResponse(
        UUID id,
        String name,
        String slug,
        TenantStatus status,
        String currencyCode,
        String timezone,
        boolean currencyLocked) {

    public static TenantResponse of(Tenant tenant, boolean currencyLocked) {
        return new TenantResponse(tenant.getId(), tenant.getName(), tenant.getSlug(), tenant.getStatus(),
            tenant.getCurrencyCode(), tenant.getTimezone(), currencyLocked);
    }
}
