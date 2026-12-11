package lk.serveflow.menu.internal.dto;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

/** One modifier group with its options and the items that use it (FR-076–FR-078). */
public record ModifierGroupDetailResponse(
        UUID id,
        String name,
        int minSelections,
        int maxSelections,
        boolean isActive,
        @ArraySchema(arraySchema = @Schema(description = "Every option, inactive ones included, by displayOrder, "
            + "then name, then id"))
        List<ModifierOptionResponse> options,
        @ArraySchema(arraySchema = @Schema(description = "Every item the group is attached to, active or not, "
            + "by name ignoring case, then id"))
        List<ItemSummary> usedByItems) {

    /** An item that uses the group. */
    public record ItemSummary(UUID id, String name) {
    }

    public ModifierGroupDetailResponse {
        options = List.copyOf(options);
        usedByItems = List.copyOf(usedByItems);
    }

    public static ModifierGroupDetailResponse of(ModifierGroupResponse group, List<ItemSummary> usedByItems) {
        return new ModifierGroupDetailResponse(group.id(), group.name(), group.minSelections(),
            group.maxSelections(), group.isActive(), group.options(), usedByItems);
    }
}
