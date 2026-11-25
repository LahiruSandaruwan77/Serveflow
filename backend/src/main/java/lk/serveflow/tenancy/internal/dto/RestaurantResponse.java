package lk.serveflow.tenancy.internal.dto;

import java.util.UUID;

import lk.serveflow.tenancy.internal.model.Restaurant;
import lk.serveflow.tenancy.internal.model.RestaurantStatus;

/** A restaurant as returned by {@code GET /api/v1/tenants/{tenantId}/restaurants} (issue #16). */
public record RestaurantResponse(
        UUID id,
        String name,
        String description,
        String logoUrl,
        RestaurantStatus status) {

    public static RestaurantResponse of(Restaurant restaurant) {
        return new RestaurantResponse(restaurant.getId(), restaurant.getName(), restaurant.getDescription(),
            restaurant.getLogoUrl(), restaurant.getStatus());
    }
}
