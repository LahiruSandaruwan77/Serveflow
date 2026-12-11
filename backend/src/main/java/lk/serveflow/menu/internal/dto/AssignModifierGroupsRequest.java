package lk.serveflow.menu.internal.dto;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * {@code PUT …/items/{itemId}/modifier-groups} body (FR-078): the item's groups in their order, replacing
 * the current list. Every id must be a group of the same restaurant (BR-005); the same id twice is
 * {@code VALIDATION_FAILED}, checked by the service.
 */
public record AssignModifierGroupsRequest(
        @Schema(description = "Group ids of this restaurant, each at most once, first to last; empty detaches "
            + "every group; at most 50")
        @NotNull @Size(max = MAX_GROUPS) List<@NotNull UUID> groupIds) {

    /** The most groups one item may have. */
    public static final int MAX_GROUPS = 50;
}
