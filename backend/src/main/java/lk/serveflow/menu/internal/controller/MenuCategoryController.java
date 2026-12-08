package lk.serveflow.menu.internal.controller;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lk.serveflow.menu.internal.dto.CategoryResponse;
import lk.serveflow.menu.internal.dto.CreateCategoryRequest;
import lk.serveflow.menu.internal.dto.ReorderCategoriesRequest;
import lk.serveflow.menu.internal.dto.UpdateCategoryRequest;
import lk.serveflow.menu.internal.exception.MenuCategoryNotFoundException;
import lk.serveflow.menu.internal.service.MenuCategoryService;
import lk.serveflow.shared.Uuids;
import lk.serveflow.tenancy.api.RestaurantNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Menu categories (FR-020, FR-021, BR-005, issue #33). The {@code tenantId} path variable is bound only
 * for the OpenAPI description: the tenant used is the one in the tenant context.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/restaurants/{restaurantId}/categories")
@Tag(name = "Menu categories")
class MenuCategoryController {

    static final String WHO = "OWNER, or a MANAGER with all branches or at least one branch of this restaurant "
        + "(SRS 2.5, decision D3). An inactive restaurant's menu can still be read and edited (ADR-12). ";
    static final String ERRORS_401 = "UNAUTHORIZED: missing, expired or invalid access token";
    static final String ERRORS_403 = "FORBIDDEN (CASHIER or KITCHEN_STAFF), RESTAURANT_FORBIDDEN (a MANAGER with "
        + "no branch of this restaurant), ACCOUNT_INACTIVE, PASSWORD_CHANGE_REQUIRED, MEMBERSHIP_INACTIVE or "
        + "TENANT_SUSPENDED (BR-031)";
    static final String ERRORS_404 = "RESTAURANT_NOT_FOUND (unknown, malformed or another tenant's restaurant), or "
        + "TENANT_NOT_FOUND (malformed tenant id, unknown tenant, or not a member)";
    static final String ERRORS_400 = "VALIDATION_FAILED (with per-field errors, also for explicit null and unknown "
        + "fields such as restaurantId or tenantId) or MALFORMED_REQUEST";

    private final MenuCategoryService categoryService;

    MenuCategoryController(MenuCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(summary = "List a restaurant's menu categories (FR-021)", description = WHO
        + "Every category, inactive ones included, ordered by displayOrder, then name, then id. Not paged.")
    @ApiResponse(responseCode = "200", description = "The categories in menu order")
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    List<CategoryResponse> list(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                                @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                                @PathVariable String restaurantId) {
        return categoryService.list(restaurant(restaurantId));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a menu category (FR-020)", description = WHO
        + "The category belongs to the restaurant in the path. It is appended: displayOrder is the highest "
        + "in the restaurant + 1 (1 for the first); use PUT …/categories/order to move it. isActive defaults "
        + "to true. Names need not be unique. No audit entry (FR-068 lists no category action).")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "400", description = ERRORS_400, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    CategoryResponse create(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                            @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                            @PathVariable String restaurantId,
                            @Valid @RequestBody CreateCategoryRequest request) {
        return categoryService.create(restaurant(restaurantId), request);
    }

    @PatchMapping(path = "/{categoryId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Rename, activate or deactivate a menu category (FR-021)", description = WHO
        + "Every field is optional: an absent field is unchanged, and null is rejected (neither can be cleared). "
        + "A category is never deleted: set isActive false. Deactivating a category leaves its items' own "
        + "isActive unchanged; the public menu hides items of inactive categories. A request that changes "
        + "nothing returns the current values.")
    @ApiResponse(responseCode = "200", description = "The category after the change")
    @ApiResponse(responseCode = "400", description = ERRORS_400, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "MENU_CATEGORY_NOT_FOUND (unknown, malformed, or another "
        + "restaurant's or tenant's category), or " + ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    CategoryResponse update(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                            @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                            @PathVariable String restaurantId,
                            @Parameter(description = "Category id", schema = @Schema(type = "string", format = "uuid"))
                            @PathVariable String categoryId,
                            @Valid @RequestBody UpdateCategoryRequest request) {
        UUID restaurant = restaurant(restaurantId);
        return categoryService.update(restaurant,
            Uuids.parse(categoryId).orElseThrow(MenuCategoryNotFoundException::new), request);
    }

    @PutMapping(path = "/order", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Reorder a restaurant's menu categories (FR-021)", description = WHO
        + "orderedIds must contain every category id of the restaurant, inactive ones included, each exactly "
        + "once; the categories get displayOrder 1..n in that order. An empty list is valid only when the "
        + "restaurant has no categories. Two reorders at the same time run one after the other (the "
        + "restaurant's category rows are locked), so the result is one of the two orders, never a mix.")
    @ApiResponse(responseCode = "200", description = "Every category in the new order")
    @ApiResponse(responseCode = "400", description = ERRORS_400 + "; also a null or malformed id",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "INVALID_ORDER: an id is missing, extra, unknown, another "
        + "restaurant's, or repeated; nothing is changed", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    List<CategoryResponse> reorder(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                                   @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                                   @PathVariable String restaurantId,
                                   @Valid @RequestBody ReorderCategoriesRequest request) {
        return categoryService.reorder(restaurant(restaurantId), request);
    }

    static UUID restaurant(String restaurantId) {
        return Uuids.parse(restaurantId).orElseThrow(RestaurantNotFoundException::new);
    }
}
