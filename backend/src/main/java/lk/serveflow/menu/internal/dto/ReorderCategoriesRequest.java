package lk.serveflow.menu.internal.dto;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * {@code PUT …/categories/order} body (FR-021): every category id of the restaurant, inactive ones
 * included, each exactly once, in the new order.
 */
public record ReorderCategoriesRequest(
        @Schema(description = "Every category id of the restaurant, each once, first to last")
        @NotNull @Size(max = 1000) List<@NotNull UUID> orderedIds) {
}
