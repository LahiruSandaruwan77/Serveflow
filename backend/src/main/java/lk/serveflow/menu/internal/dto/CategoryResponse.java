package lk.serveflow.menu.internal.dto;

import java.util.UUID;

import lk.serveflow.menu.internal.model.MenuCategory;

/** A menu category (FR-020, FR-021). */
public record CategoryResponse(UUID id, String name, int displayOrder, boolean isActive) {

    public static CategoryResponse of(MenuCategory category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDisplayOrder(),
            category.isActive());
    }
}
