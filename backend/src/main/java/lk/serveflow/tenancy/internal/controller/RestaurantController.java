package lk.serveflow.tenancy.internal.controller;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lk.serveflow.shared.Uuids;
import lk.serveflow.shared.web.ClientIp;
import lk.serveflow.tenancy.internal.dto.CreateRestaurantRequest;
import lk.serveflow.tenancy.internal.dto.RestaurantResponse;
import lk.serveflow.tenancy.internal.dto.UpdateRestaurantRequest;
import lk.serveflow.tenancy.internal.exception.RestaurantNotFoundException;
import lk.serveflow.tenancy.internal.service.RestaurantService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Restaurants (FR-011, BR-002, ADR-12, issues #16, #29). As in {@link BranchController}, {@code tenantId}
 * is bound only for the OpenAPI description; the tenant comes from the tenant context.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/restaurants")
@Tag(name = "Restaurants")
class RestaurantController {

    private static final String TENANT_ERRORS_403 =
        "ACCOUNT_INACTIVE, MEMBERSHIP_INACTIVE or TENANT_SUSPENDED (BR-031)";
    private static final String TENANT_ERRORS_404 =
        "TENANT_NOT_FOUND: malformed tenant id, unknown tenant, or not a member (same body in every case)";
    private static final String RESTAURANT_404 = "RESTAURANT_NOT_FOUND (unknown, malformed or another tenant's "
        + "restaurant), or " + TENANT_ERRORS_404;

    private final RestaurantService restaurantService;

    RestaurantController(RestaurantService restaurantService) {
        this.restaurantService = restaurantService;
    }

    @GetMapping
    @Operation(summary = "List restaurants", description = "Any member of the tenant. Ordered by name.")
    @ApiResponse(responseCode = "200", description = "The tenant's restaurants")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    List<RestaurantResponse> list(@Parameter(description = "Tenant id") @PathVariable UUID tenantId) {
        return restaurantService.list();
    }

    @GetMapping("/{restaurantId}")
    @Operation(summary = "Get a restaurant (FR-011)", description = "Any member of the tenant.")
    @ApiResponse(responseCode = "200", description = "The restaurant")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = RESTAURANT_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    RestaurantResponse get(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                           @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                           @PathVariable String restaurantId) {
        return restaurantService.get(parse(restaurantId));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a restaurant (FR-011, BR-002)",
        description = "OWNER only (SRS 2.5). The restaurant belongs to the tenant in the path. A blank "
            + "description is stored as none. Writes a RESTAURANT_CREATED audit entry.")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (with per-field errors) or MALFORMED_REQUEST",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "FORBIDDEN (not an OWNER), or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    RestaurantResponse create(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                              @Valid @RequestBody CreateRestaurantRequest request, HttpServletRequest http) {
        return restaurantService.create(request, ClientIp.of(http));
    }

    @PatchMapping(path = "/{restaurantId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Edit a restaurant (FR-011, ADR-12)",
        description = "OWNER only (SRS 2.5). Every field is optional: an absent field is unchanged; "
            + "description: null clears it, and null is rejected for the other fields. A restaurant is never "
            + "deleted: set status INACTIVE instead, which is refused while it has ACTIVE branches; "
            + "reactivating is always allowed. Writes a RESTAURANT_UPDATED audit entry listing only the changed "
            + "fields with old and new values; a request that changes nothing returns the current values and "
            + "writes none.")
    @ApiResponse(responseCode = "200", description = "The restaurant after the change")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (with per-field errors, also for null "
        + "and unknown fields) or MALFORMED_REQUEST",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "FORBIDDEN (not an OWNER), or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = RESTAURANT_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "RESTAURANT_HAS_ACTIVE_BRANCHES: deactivate its branches first",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    RestaurantResponse update(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                              @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                              @PathVariable String restaurantId,
                              @Valid @RequestBody UpdateRestaurantRequest request, HttpServletRequest http) {
        return restaurantService.update(parse(restaurantId), request, ClientIp.of(http));
    }

    private static UUID parse(String restaurantId) {
        return Uuids.parse(restaurantId).orElseThrow(RestaurantNotFoundException::new);
    }
}
