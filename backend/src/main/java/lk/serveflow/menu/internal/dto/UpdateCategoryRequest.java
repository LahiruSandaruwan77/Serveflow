package lk.serveflow.menu.internal.dto;

import java.util.Optional;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lk.serveflow.menu.internal.model.MenuCategory;

/**
 * {@code PATCH …/categories/{categoryId}} body (FR-021, SRS 5.2 PATCH semantics). An absent field (Java
 * {@code null}) is unchanged; neither field can be cleared, so an explicit JSON {@code null}
 * ({@code Optional.empty()}) fails validation. The order changes only through {@code PUT …/order}.
 */
public record UpdateCategoryRequest(
        @Schema(description = "Trimmed; at most 100 characters")
        Optional<@NotBlank @Size(max = MenuCategory.NAME_MAX) String> name,
        @Schema(description = "false deactivates the category; its items keep their own isActive")
        Optional<@NotNull Boolean> isActive) {

    public UpdateCategoryRequest {
        name = name == null ? null : name.map(String::trim);
    }
}
