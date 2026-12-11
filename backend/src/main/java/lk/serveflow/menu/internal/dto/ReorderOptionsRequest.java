package lk.serveflow.menu.internal.dto;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * {@code PUT …/modifier-groups/{groupId}/options/order} body (FR-077): every option id of the group,
 * inactive ones included, each exactly once, in the new order.
 */
public record ReorderOptionsRequest(
        @Schema(description = "Every option id of the group, each once, first to last")
        @NotNull @Size(max = 1000) List<@NotNull UUID> orderedIds) {
}
