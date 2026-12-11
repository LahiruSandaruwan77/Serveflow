package lk.serveflow.menu.internal.controller;

import static lk.serveflow.menu.internal.controller.MenuCategoryController.ERRORS_401;

import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lk.serveflow.menu.internal.dto.BranchMenuItemResponse;
import lk.serveflow.menu.internal.dto.ReplaceBranchMenuItemRequest;
import lk.serveflow.menu.internal.dto.UpdateAvailabilityRequest;
import lk.serveflow.menu.internal.service.BranchMenuService;
import lk.serveflow.shared.Uuids;
import lk.serveflow.shared.web.ClientIp;
import lk.serveflow.shared.web.PageResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * A branch's menu: price overrides and availability (FR-024, FR-025, BR-006, BR-009, issue #35). As in
 * {@link MenuCategoryController}, {@code tenantId} is bound only for the OpenAPI description. A malformed
 * branch or item id is passed on as {@code null}, so the role check still comes first and the id then
 * gets the same 404 as an unknown one.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/branches/{branchId}/menu-items")
@Tag(name = "Branch menu")
class BranchMenuController {

    private static final String ROW_RULES = "Without a row for the item, the branch sells it available at the base "
        + "price (BR-006). An inactive branch or item can still be read and edited (ADR-12). ";
    private static final String ERRORS_403_READ = "BRANCH_FORBIDDEN (a member restricted to other branches, BR-004), "
        + "ACCOUNT_INACTIVE, PASSWORD_CHANGE_REQUIRED, MEMBERSHIP_INACTIVE or TENANT_SUSPENDED (BR-031)";
    private static final String ERRORS_403_PRICE = "FORBIDDEN (CASHIER or KITCHEN_STAFF), " + ERRORS_403_READ;
    private static final String ERRORS_404_BRANCH = "BRANCH_NOT_FOUND (unknown, malformed or another tenant's "
        + "branch), or TENANT_NOT_FOUND (malformed tenant id, unknown tenant, or not a member)";
    private static final String ERRORS_404_ITEM = "ITEM_NOT_FOUND (unknown or malformed item id, an item of another "
        + "restaurant of the tenant, or another tenant's item; BR-006), or " + ERRORS_404_BRANCH;
    private static final String ERRORS_400_BODY = "VALIDATION_FAILED (with per-field errors, also for unknown fields "
        + "such as restaurantId) or MALFORMED_REQUEST";

    private final BranchMenuService service;

    BranchMenuController(BranchMenuService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List a branch's menu with branch prices and availability (FR-024, FR-025)", description =
        "Any member who may use the branch (OWNER, MANAGER, CASHIER, KITCHEN_STAFF). Every item of the branch's "
        + "restaurant, inactive ones included, with basePrice, priceOverride (null when none), effectivePrice and "
        + "isAvailable. " + ROW_RULES + "Filters: categoryId (a category of another restaurant matches nothing), "
        + "available (true also matches items without a row), hasOverride, active (the item's own flag), hasImage, "
        + "and q (case-insensitive substring of the name; %, _ and \\ match literally; at most 100 characters). "
        + "Paged: page is 0-based (default 0), size 1–100 (default 20). sort is displayOrder (the item's own "
        + "order), name or effectivePrice, optionally with ,asc or ,desc; without sort the order is the menu "
        + "order: category displayOrder, item displayOrder, name. Ties are ordered by item id. The number of SQL "
        + "statements does not depend on the page size (NFR-011).")
    @ApiResponse(responseCode = "200", description = "One page of the branch's items with the total count")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED: malformed categoryId, available, "
        + "hasOverride, active or hasImage not true or false, q longer than 100 characters, or invalid page, size "
        + "or sort (errors names each parameter)", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403_READ, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ERRORS_404_BRANCH, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    PageResponse<BranchMenuItemResponse> list(
            @Parameter(description = "Tenant id") @PathVariable UUID tenantId,
            @Parameter(description = "Branch id", schema = @Schema(type = "string", format = "uuid"))
            @PathVariable String branchId,
            @Parameter(description = "Only items of this category", schema = @Schema(type = "string", format = "uuid"))
            @RequestParam(required = false) String categoryId,
            @Parameter(description = "true: available here (also without a row); false: sold out here",
                schema = @Schema(type = "boolean"))
            @RequestParam(required = false) String available,
            @Parameter(description = "true: the branch has its own price", schema = @Schema(type = "boolean"))
            @RequestParam(required = false) String hasOverride,
            @Parameter(description = "The item's own isActive", schema = @Schema(type = "boolean"))
            @RequestParam(required = false) String active,
            @Parameter(description = "true: the item has an image URL", schema = @Schema(type = "boolean"))
            @RequestParam(required = false) String hasImage,
            @Parameter(description = "Name contains, ignoring case; at most 100 characters")
            @RequestParam(required = false) String q,
            @Parameter(description = "0-based page number", schema = @Schema(type = "integer", defaultValue = "0"))
            @RequestParam(required = false) String page,
            @Parameter(description = "Page size, 1–100", schema = @Schema(type = "integer", defaultValue = "20"))
            @RequestParam(required = false) String size,
            @Parameter(description = "displayOrder, name or effectivePrice, optionally followed by ,asc or ,desc")
            @RequestParam(required = false) String sort) {
        return service.list(id(branchId), categoryId, available, hasOverride, active, hasImage, q, page, size, sort);
    }

    @PutMapping(path = "/{itemId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Set a branch's price and availability for an item (FR-024, FR-025)", description =
        "OWNER, or a MANAGER of this branch (SRS 2.5). A full replacement of both fields: both keys are required; "
        + "\"priceOverride\": null means the branch uses the base price (the row is kept). priceOverride is 0 or "
        + "more with at most two decimals and is never rounded (ADR-06). A price change applies to new orders "
        + "only: orders already placed keep the price they were created with (BR-009). The item must belong to "
        + "the branch's restaurant (BR-006). " + ROW_RULES + "Creates the branch's row for the item when there is "
        + "none, otherwise updates it; repeating the request changes nothing. A real override change writes a "
        + "PRICE_CHANGED audit entry and a real availability change an AVAILABILITY_CHANGED entry (FR-068), the "
        + "latter also publishes ItemAvailabilityChanged after commit (ADR-04); none of these when the value is "
        + "equal (e.g. 10.0 and 10.00). Sold out stays until someone sets it back (decision D1).")
    @ApiResponse(responseCode = "200", description = "The item as on the branch's menu after the change (also when "
        + "the row was just created)")
    @ApiResponse(responseCode = "400", description = ERRORS_400_BODY + "; e.g. a missing priceOverride key, a "
        + "missing or null isAvailable, priceOverride 10.999, -1, \"abc\" or more than 10 integer digits",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403_PRICE, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ERRORS_404_ITEM, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    BranchMenuItemResponse replace(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                                   @Parameter(description = "Branch id", schema = @Schema(type = "string", format = "uuid"))
                                   @PathVariable String branchId,
                                   @Parameter(description = "Menu item id", schema = @Schema(type = "string", format = "uuid"))
                                   @PathVariable String itemId,
                                   @Valid @RequestBody ReplaceBranchMenuItemRequest request, HttpServletRequest http) {
        return service.replace(id(branchId), id(itemId), request, ClientIp.of(http));
    }

    @PutMapping(path = "/{itemId}/availability", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Mark an item sold out or available at a branch (FR-024)", description =
        "OWNER, or a MANAGER, CASHIER or KITCHEN_STAFF member of this branch (SRS 2.5: toggle availability). "
        + "Never reads or changes the price. The item must belong to the branch's restaurant (BR-006). " + ROW_RULES
        + "Creates the branch's row for the item when there is none; repeating the request changes nothing. A "
        + "real change writes an AVAILABILITY_CHANGED audit entry (FR-068) and publishes ItemAvailabilityChanged "
        + "after commit (ADR-04). Sold out stays until someone sets it back (decision D1).")
    @ApiResponse(responseCode = "200", description = "The item as on the branch's menu after the change")
    @ApiResponse(responseCode = "400", description = ERRORS_400_BODY + "; e.g. a missing or null isAvailable",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403_READ, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ERRORS_404_ITEM, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    BranchMenuItemResponse setAvailability(
            @Parameter(description = "Tenant id") @PathVariable UUID tenantId,
            @Parameter(description = "Branch id", schema = @Schema(type = "string", format = "uuid"))
            @PathVariable String branchId,
            @Parameter(description = "Menu item id", schema = @Schema(type = "string", format = "uuid"))
            @PathVariable String itemId,
            @Valid @RequestBody UpdateAvailabilityRequest request, HttpServletRequest http) {
        return service.setAvailability(id(branchId), id(itemId), request, ClientIp.of(http));
    }

    /** A malformed id is {@code null}; the service turns it into the 404 of an unknown id. */
    private static UUID id(String value) {
        return Uuids.parse(value).orElse(null);
    }
}
