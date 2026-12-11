package lk.serveflow.menu.internal.repository;

import java.util.UUID;

/** A row of {@link ItemModifierGroupRepository#findItemsUsing}: an item's id and name. */
public record ItemRef(UUID id, String name) {
}
