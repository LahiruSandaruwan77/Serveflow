package lk.serveflow.tenancy.internal.controller;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lk.serveflow.tenancy.internal.dto.RestaurantResponse;
import lk.serveflow.tenancy.internal.service.RestaurantService;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Restaurants (BR-002, issue #16). As in {@link BranchController}, {@code tenantId} is bound only for
 * the OpenAPI description; the tenant comes from the tenant context.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/restaurants")
@Tag(name = "Restaurants")
class RestaurantController {

    private final RestaurantService restaurantService;

    RestaurantController(RestaurantService restaurantService) {
        this.restaurantService = restaurantService;
    }

    @GetMapping
    @Operation(summary = "List restaurants", description = "Any member of the tenant. Ordered by name.")
    @ApiResponse(responseCode = "200", description = "The tenant's restaurants")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "ACCOUNT_INACTIVE, MEMBERSHIP_INACTIVE or TENANT_SUSPENDED (BR-031)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "TENANT_NOT_FOUND: malformed tenant id, unknown tenant, or not a "
        + "member (same body in every case)", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    List<RestaurantResponse> list(@Parameter(description = "Tenant id") @PathVariable UUID tenantId) {
        return restaurantService.list();
    }
}
