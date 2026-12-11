package lk.serveflow.menu.internal.dto;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import lk.serveflow.menu.internal.model.ModifierGroup;

/** A modifier group with its options (FR-076, FR-077). */
public record ModifierGroupResponse(
        UUID id,
        String name,
        int minSelections,
        int maxSelections,
        boolean isActive,
        @ArraySchema(arraySchema = @Schema(description = "Every option, inactive ones included, by displayOrder, "
            + "then name, then id"))
        List<ModifierOptionResponse> options) {

    public ModifierGroupResponse {
        options = List.copyOf(options);
    }

    public static ModifierGroupResponse of(ModifierGroup group, List<ModifierOptionResponse> options) {
        return new ModifierGroupResponse(group.getId(), group.getName(), group.getMinSelections(),
            group.getMaxSelections(), group.isActive(), options);
    }
}
