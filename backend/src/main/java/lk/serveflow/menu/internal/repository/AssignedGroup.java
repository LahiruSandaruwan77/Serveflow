package lk.serveflow.menu.internal.repository;

import java.util.UUID;

/** A row of {@link ItemModifierGroupRepository#findGroupsOfItems}: one group attached to one item. */
public record AssignedGroup(UUID itemId, UUID groupId, String name, boolean active) {
}
