package lk.serveflow.menu.internal.dto;

import java.util.UUID;

import lk.serveflow.menu.internal.repository.AssignedGroup;

/**
 * A modifier group attached to an item, as listed in the item's {@code modifierGroups} (FR-078), in the
 * item's order. {@code isActive} lets the editor show inactive attached groups.
 */
public record ItemModifierGroupResponse(UUID id, String name, boolean isActive) {

    public static ItemModifierGroupResponse of(AssignedGroup group) {
        return new ItemModifierGroupResponse(group.groupId(), group.name(), group.active());
    }
}
