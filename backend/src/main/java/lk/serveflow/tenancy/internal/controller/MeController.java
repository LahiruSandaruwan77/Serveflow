package lk.serveflow.tenancy.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lk.serveflow.identity.api.CurrentUser;
import lk.serveflow.tenancy.internal.dto.MeResponse;
import lk.serveflow.tenancy.internal.service.MeService;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/v1/me} (FR-070, issue #15). Lives in tenancy, not identity: it combines the user
 * (read through {@code identity.api}) with tenant memberships (owned here). Tenancy already depends
 * on identity's API, so identity never has to depend on tenancy and the modules form no cycle.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Auth")
class MeController {

    private final CurrentUser currentUser;
    private final MeService meService;

    MeController(CurrentUser currentUser, MeService meService) {
        this.currentUser = currentUser;
        this.meService = meService;
    }

    @GetMapping("/me")
    @Operation(summary = "Current user and memberships (FR-070)",
        description = "Lists ACTIVE memberships only. Suspended tenants are included with tenantStatus; "
            + "branchIds lists the assigned branches when allBranches is false.")
    @ApiResponse(responseCode = "200", description = "The user and their memberships")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "ACCOUNT_INACTIVE", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    MeResponse me() {
        return meService.me(currentUser.id());
    }
}
