package lk.serveflow.menu.internal.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lk.serveflow.menu.internal.model.MenuCategory;

/**
 * {@code POST /api/v1/tenants/{tenantId}/restaurants/{restaurantId}/categories} body (FR-020). The
 * restaurant and tenant come from the path; {@code restaurantId} or {@code tenantId} in the body are
 * unknown fields and rejected. The display order is not set here: a new category goes to the end.
 */
public record CreateCategoryRequest(
        @Schema(description = "Trimmed; at most 100 characters", example = "Burgers")
        @NotBlank @Size(max = MenuCategory.NAME_MAX) String name,
        @Schema(description = "Optional, default true")
        Boolean isActive) {

    /** The name is trimmed before validation. */
    public CreateCategoryRequest {
        name = name == null ? null : name.trim();
    }
}
