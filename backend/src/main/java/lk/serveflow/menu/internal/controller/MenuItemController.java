package lk.serveflow.menu.internal.controller;

import static lk.serveflow.menu.internal.controller.MenuCategoryController.ERRORS_400;
import static lk.serveflow.menu.internal.controller.MenuCategoryController.ERRORS_401;
import static lk.serveflow.menu.internal.controller.MenuCategoryController.ERRORS_403;
import static lk.serveflow.menu.internal.controller.MenuCategoryController.ERRORS_404;
import static lk.serveflow.menu.internal.controller.MenuCategoryController.WHO;
import static lk.serveflow.menu.internal.controller.MenuCategoryController.restaurant;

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
import lk.serveflow.menu.internal.dto.AssignModifierGroupsRequest;
import lk.serveflow.menu.internal.dto.CreateItemRequest;
import lk.serveflow.menu.internal.dto.ItemModifierGroupResponse;
import lk.serveflow.menu.internal.dto.ItemResponse;
import lk.serveflow.menu.internal.dto.UpdateItemRequest;
import lk.serveflow.menu.internal.exception.ItemNotFoundException;
import lk.serveflow.menu.internal.service.ItemModifierAssignmentService;
import lk.serveflow.menu.internal.service.MenuItemService;
import lk.serveflow.shared.Uuids;
import lk.serveflow.shared.web.ClientIp;
import lk.serveflow.shared.web.PageResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Menu items (FR-022, FR-023, BR-005, BR-009, ADR-06, NFR-011, issue #33) and their modifier groups
 * (FR-078, issue #34). As in {@link MenuCategoryController}, {@code tenantId} is bound only for the
 * OpenAPI description. Every item response carries {@code modifierGroups}, filled with one batched query.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/restaurants/{restaurantId}/items")
@Tag(name = "Menu items")
class MenuItemController {

    private static final String ITEM_404 = "ITEM_NOT_FOUND (unknown, malformed, or another restaurant's or "
        + "tenant's item), or " + ERRORS_404;
    private static final String ITEM_422 = "CATEGORY_NOT_FOUND (categoryId is unknown, or a category of another "
        + "restaurant or tenant, BR-005) or INVALID_IMAGE_URL (imageUrl is not null; image upload comes later)";

    private final MenuItemService itemService;
    private final ItemModifierAssignmentService assignmentService;

    MenuItemController(MenuItemService itemService, ItemModifierAssignmentService assignmentService) {
        this.itemService = itemService;
        this.assignmentService = assignmentService;
    }

    @GetMapping
    @Operation(summary = "List a restaurant's menu items (FR-023)", description = WHO
        + "Inactive items are included. Filters: categoryId (a category of another restaurant matches "
        + "nothing), active, and q (case-insensitive substring of the name; %, _ and \\ match literally; at "
        + "most 100 characters). Paged: page is 0-based (default 0), size 1–100 (default 20). sort is "
        + "displayOrder (the item's own order), name, basePrice or updatedAt, optionally with ,asc or ,desc; "
        + "without sort the order is the menu order: category displayOrder, item displayOrder, name. Ties "
        + "are ordered by id. The number of SQL statements does not depend on the page size (NFR-011).")
    @ApiResponse(responseCode = "200", description = "One page of items with the total count")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED: malformed categoryId, active not "
        + "true or false, q longer than 100 characters, or invalid page, size or sort (errors names each "
        + "parameter)", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    PageResponse<ItemResponse> list(
            @Parameter(description = "Tenant id") @PathVariable UUID tenantId,
            @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
            @PathVariable String restaurantId,
            @Parameter(description = "Only items of this category", schema = @Schema(type = "string", format = "uuid"))
            @RequestParam(required = false) String categoryId,
            @Parameter(description = "true or false; both when absent", schema = @Schema(type = "boolean"))
            @RequestParam(required = false) String active,
            @Parameter(description = "Name contains, ignoring case; at most 100 characters")
            @RequestParam(required = false) String q,
            @Parameter(description = "0-based page number", schema = @Schema(type = "integer", defaultValue = "0"))
            @RequestParam(required = false) String page,
            @Parameter(description = "Page size, 1–100", schema = @Schema(type = "integer", defaultValue = "20"))
            @RequestParam(required = false) String size,
            @Parameter(description = "displayOrder, name, basePrice or updatedAt, optionally followed by ,asc or ,desc")
            @RequestParam(required = false) String sort) {
        return itemService.list(restaurant(restaurantId), categoryId, active, q, page, size, sort);
    }

    @GetMapping("/{itemId}")
    @Operation(summary = "Get a menu item (FR-023)", description = WHO)
    @ApiResponse(responseCode = "200", description = "The item")
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ITEM_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ItemResponse get(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                     @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                     @PathVariable String restaurantId,
                     @Parameter(description = "Item id", schema = @Schema(type = "string", format = "uuid"))
                     @PathVariable String itemId) {
        UUID restaurant = restaurant(restaurantId);
        return itemService.get(restaurant, item(itemId));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a menu item (FR-022)", description = WHO
        + "categoryId must be a category of this restaurant (BR-005). basePrice is 0 or more with at most two "
        + "decimals and is never rounded (ADR-06); it is returned with two decimals. description, imageUrl, "
        + "displayOrder and isActive are optional; without displayOrder the item goes to the end of its "
        + "category. imageUrl must be null until image upload exists. No audit entry.")
    @ApiResponse(responseCode = "201", description = "Created; modifierGroups is empty (attach groups with "
        + "PUT …/items/{itemId}/modifier-groups)")
    @ApiResponse(responseCode = "400", description = ERRORS_400 + "; e.g. basePrice 10.999, -1, \"abc\" or too large",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = ITEM_422, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ItemResponse create(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                        @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                        @PathVariable String restaurantId,
                        @Valid @RequestBody CreateItemRequest request) {
        return itemService.create(restaurant(restaurantId), request);
    }

    @PatchMapping(path = "/{itemId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Edit, move, activate or deactivate a menu item (FR-023)", description = WHO
        + "Every field is optional: an absent field is unchanged; null clears description and imageUrl and is "
        + "rejected for the other fields. A new categoryId must be a category of this restaurant; without "
        + "displayOrder the moved item goes to the end of the new category. Other items are never shifted. "
        + "An item is never deleted: set isActive false. A basePrice change writes a PRICE_CHANGED audit "
        + "entry with the old and new price (none when the value is equal, e.g. 10.0 and 10.00); orders "
        + "already placed keep the price they were created with (BR-009). A request that changes nothing "
        + "returns the current values and leaves updatedAt unchanged.")
    @ApiResponse(responseCode = "200", description = "The item after the change")
    @ApiResponse(responseCode = "400", description = ERRORS_400, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ITEM_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = ITEM_422, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ItemResponse update(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                        @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                        @PathVariable String restaurantId,
                        @Parameter(description = "Item id", schema = @Schema(type = "string", format = "uuid"))
                        @PathVariable String itemId,
                        @Valid @RequestBody UpdateItemRequest request, HttpServletRequest http) {
        UUID restaurant = restaurant(restaurantId);
        return itemService.update(restaurant, item(itemId), request, ClientIp.of(http));
    }

    @PutMapping(path = "/{itemId}/modifier-groups", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Set a menu item's modifier groups and their order (FR-078)", description = WHO
        + "groupIds replaces the item's list; its order becomes the groups' order on this item (decision D2). "
        + "Every id must be a group of this restaurant (BR-005), active or not; each at most once; at most 50. "
        + "An empty list detaches every group. Detaching removes only the link: orders already placed keep "
        + "their modifiers (BR-030). Sending the current list again changes nothing. Two requests for one item "
        + "at the same time run one after the other, so the result is one of the two lists, never a mix. The "
        + "item's updatedAt is not changed. No audit entry.")
    @ApiResponse(responseCode = "200", description = "The item's groups in their new order, as in the item's "
        + "modifierGroups")
    @ApiResponse(responseCode = "400", description = ERRORS_400 + "; also the same group id twice, a null or "
        + "malformed id, or more than 50 ids", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ITEM_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "MODIFIER_GROUP_NOT_FOUND: an id is unknown, or a group of "
        + "another restaurant or tenant (BR-005); nothing is changed", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    List<ItemModifierGroupResponse> replaceModifierGroups(
            @Parameter(description = "Tenant id") @PathVariable UUID tenantId,
            @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
            @PathVariable String restaurantId,
            @Parameter(description = "Item id", schema = @Schema(type = "string", format = "uuid"))
            @PathVariable String itemId,
            @Valid @RequestBody AssignModifierGroupsRequest request) {
        UUID restaurant = restaurant(restaurantId);
        return assignmentService.replace(restaurant, item(itemId), request);
    }

    private static UUID item(String itemId) {
        return Uuids.parse(itemId).orElseThrow(ItemNotFoundException::new);
    }
}
