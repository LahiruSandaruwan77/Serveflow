package lk.serveflow.tenancy.internal.dto;

import java.util.UUID;

/** {@code 201} body of {@code POST /api/v1/auth/register}. Does not log the user in (issue #14). */
public record RegistrationResponse(
        UUID userId,
        UUID tenantId,
        String tenantSlug,
        UUID restaurantId,
        UUID branchId) {
}
