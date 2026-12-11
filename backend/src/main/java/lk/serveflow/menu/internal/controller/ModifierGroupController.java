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
import lk.serveflow.menu.internal.dto.CreateModifierGroupRequest;
import lk.serveflow.menu.internal.dto.CreateModifierOptionRequest;
import lk.serveflow.menu.internal.dto.ModifierGroupDetailResponse;
import lk.serveflow.menu.internal.dto.ModifierGroupResponse;
import lk.serveflow.menu.internal.dto.ModifierOptionResponse;
import lk.serveflow.menu.internal.dto.ReorderOptionsRequest;
import lk.serveflow.menu.internal.dto.UpdateModifierGroupRequest;
import lk.serveflow.menu.internal.dto.UpdateModifierOptionRequest;
import lk.serveflow.menu.internal.exception.GroupNotFoundException;
import lk.serveflow.menu.internal.exception.OptionNotFoundException;
import lk.serveflow.menu.internal.service.ModifierGroupService;
import lk.serveflow.shared.Uuids;
import lk.serveflow.shared.web.ClientIp;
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
 * Modifier groups and their options (FR-076, FR-077, BR-005, BR-009, ADR-06, ADR-12, NFR-011, issue #34).
 * As in {@link MenuCategoryController}, {@code tenantId} is bound only for the OpenAPI description. A group
 * is attached to items with {@code PUT …/items/{itemId}/modifier-groups} ({@link MenuItemController}).
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/restaurants/{restaurantId}/modifier-groups")
@Tag(name = "Modifier groups")
class ModifierGroupController {

    private static final String GROUP_404 = "GROUP_NOT_FOUND (unknown, malformed, or another restaurant's or "
        + "tenant's group), or " + ERRORS_404;
    private static final String OPTION_404 = "OPTION_NOT_FOUND (unknown, malformed, or not an option of this "
        + "group), " + GROUP_404;
    private static final String MIN_422 = "GROUP_MIN_EXCEEDS_OPTIONS: the group would have fewer active options "
        + "than minSelections; nothing is changed";
    private static final String ENOUGH_OPTIONS = "A group always keeps at least minSelections active options, "
        + "whether or not it is active itself (422 GROUP_MIN_EXCEEDS_OPTIONS otherwise). ";

    private final ModifierGroupService groupService;

    ModifierGroupController(ModifierGroupService groupService) {
        this.groupService = groupService;
    }

    @GetMapping
    @Operation(summary = "List a restaurant's modifier groups with their options (FR-076, FR-077)", description = WHO
        + "Every group, inactive ones included, ordered by name ignoring case, then id (groups have no order of "
        + "their own; their order is per item, decision D2). Each group's options, inactive ones included, are "
        + "ordered by displayOrder, then name, then id. Not paged. Does not include usedByItems. The number of "
        + "SQL statements does not depend on the number of groups or options (NFR-011).")
    @ApiResponse(responseCode = "200", description = "The groups with their options")
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    List<ModifierGroupResponse> list(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                                     @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                                     @PathVariable String restaurantId) {
        return groupService.list(restaurant(restaurantId));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a modifier group with its options (FR-076, FR-077)", description = WHO
        + "The group belongs to the restaurant in the path. minSelections is 0 or more, maxSelections 1 or more, "
        + "and minSelections must not exceed maxSelections (error on maxSelections). The order of options becomes "
        + "their displayOrder 1..n; an option's additionalPrice defaults to 0 and isActive to true. "
        + ENOUGH_OPTIONS + "An empty options list is allowed only when minSelections is 0. Names need not be "
        + "unique. No audit entry.")
    @ApiResponse(responseCode = "201", description = "Created, with its options")
    @ApiResponse(responseCode = "400", description = ERRORS_400 + "; e.g. minSelections > maxSelections, "
        + "maxSelections 0, a negative minSelections, or an option's additionalPrice with 3 decimals or below 0",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = MIN_422, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ModifierGroupResponse create(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                                 @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                                 @PathVariable String restaurantId,
                                 @Valid @RequestBody CreateModifierGroupRequest request) {
        return groupService.create(restaurant(restaurantId), request);
    }

    @GetMapping("/{groupId}")
    @Operation(summary = "Get a modifier group with its options and the items using it (FR-076–FR-078)",
        description = WHO + "usedByItems lists every item the group is attached to, active or not, by name "
            + "ignoring case, then id.")
    @ApiResponse(responseCode = "200", description = "The group")
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = GROUP_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ModifierGroupDetailResponse get(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                                    @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                                    @PathVariable String restaurantId,
                                    @Parameter(description = "Modifier group id", schema = @Schema(type = "string", format = "uuid"))
                                    @PathVariable String groupId) {
        UUID restaurant = restaurant(restaurantId);
        return groupService.get(restaurant, group(groupId));
    }

    @PatchMapping(path = "/{groupId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Rename a modifier group, change its selections, activate or deactivate it (FR-076)",
        description = WHO + "Every field is optional: an absent field is unchanged, and null is rejected (no "
            + "field can be cleared). min and max are checked as the resulting pair (the new value if sent, else "
            + "the current one): minSelections <= maxSelections, error on maxSelections. " + ENOUGH_OPTIONS
            + "A group is never deleted: set isActive false; reactivating always works. Items keep the group "
            + "attached either way. A request that changes nothing returns the current values. No audit entry.")
    @ApiResponse(responseCode = "200", description = "The group after the change, with its options")
    @ApiResponse(responseCode = "400", description = ERRORS_400 + "; e.g. the resulting minSelections above "
        + "maxSelections", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = GROUP_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = MIN_422 + " (minSelections raised above the number of "
        + "active options)", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ModifierGroupResponse update(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                                 @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                                 @PathVariable String restaurantId,
                                 @Parameter(description = "Modifier group id", schema = @Schema(type = "string", format = "uuid"))
                                 @PathVariable String groupId,
                                 @Valid @RequestBody UpdateModifierGroupRequest request) {
        UUID restaurant = restaurant(restaurantId);
        return groupService.update(restaurant, group(groupId), request);
    }

    @PostMapping(path = "/{groupId}/options", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an option to a modifier group (FR-077)", description = WHO
        + "The option is appended: displayOrder is the highest in the group + 1. additionalPrice is 0 or more "
        + "with at most two decimals (default 0), never rounded (ADR-06), returned with two decimals; isActive "
        + "defaults to true. The option belongs to this group for its whole life. No audit entry.")
    @ApiResponse(responseCode = "201", description = "The new option")
    @ApiResponse(responseCode = "400", description = ERRORS_400 + "; e.g. additionalPrice 1.999 or -1",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = GROUP_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ModifierOptionResponse addOption(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                                     @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                                     @PathVariable String restaurantId,
                                     @Parameter(description = "Modifier group id", schema = @Schema(type = "string", format = "uuid"))
                                     @PathVariable String groupId,
                                     @Valid @RequestBody CreateModifierOptionRequest request) {
        UUID restaurant = restaurant(restaurantId);
        return groupService.addOption(restaurant, group(groupId), request);
    }

    @PatchMapping(path = "/{groupId}/options/{optionId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Rename an option, change its price, activate or deactivate it (FR-077)", description = WHO
        + "Every field is optional: an absent field is unchanged, and null is rejected. " + ENOUGH_OPTIONS
        + "An option is never deleted: set isActive false. A changed additionalPrice applies to new orders only: "
        + "orders already placed keep the price they were created with (BR-009); it writes a PRICE_CHANGED audit "
        + "entry with the old and new price (none when equal, e.g. 250.0 and 250.00). A request that changes "
        + "nothing returns the current values.")
    @ApiResponse(responseCode = "200", description = "The option after the change")
    @ApiResponse(responseCode = "400", description = ERRORS_400, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = OPTION_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = MIN_422 + " (deactivating an option the group needs)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ModifierOptionResponse updateOption(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                                        @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                                        @PathVariable String restaurantId,
                                        @Parameter(description = "Modifier group id", schema = @Schema(type = "string", format = "uuid"))
                                        @PathVariable String groupId,
                                        @Parameter(description = "Option id", schema = @Schema(type = "string", format = "uuid"))
                                        @PathVariable String optionId,
                                        @Valid @RequestBody UpdateModifierOptionRequest request, HttpServletRequest http) {
        UUID restaurant = restaurant(restaurantId);
        UUID group = group(groupId);
        UUID option = Uuids.parse(optionId).orElseThrow(OptionNotFoundException::new);
        return groupService.updateOption(restaurant, group, option, request, ClientIp.of(http));
    }

    @PutMapping(path = "/{groupId}/options/order", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Reorder the options of a modifier group (FR-077)", description = WHO
        + "orderedIds must contain every option id of the group, inactive ones included, each exactly once; the "
        + "options get displayOrder 1..n in that order. An empty list is valid only when the group has no "
        + "options. Two reorders at the same time run one after the other, never mixed.")
    @ApiResponse(responseCode = "200", description = "The group with its options in the new order")
    @ApiResponse(responseCode = "400", description = ERRORS_400 + "; also a null or malformed id",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = ERRORS_401, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = GROUP_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "INVALID_ORDER: an id is missing, extra, unknown, another "
        + "group's, or repeated; nothing is changed", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ModifierGroupResponse reorderOptions(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                                         @Parameter(description = "Restaurant id", schema = @Schema(type = "string", format = "uuid"))
                                         @PathVariable String restaurantId,
                                         @Parameter(description = "Modifier group id", schema = @Schema(type = "string", format = "uuid"))
                                         @PathVariable String groupId,
                                         @Valid @RequestBody ReorderOptionsRequest request) {
        UUID restaurant = restaurant(restaurantId);
        return groupService.reorderOptions(restaurant, group(groupId), request);
    }

    private static UUID group(String groupId) {
        return Uuids.parse(groupId).orElseThrow(GroupNotFoundException::new);
    }
}
