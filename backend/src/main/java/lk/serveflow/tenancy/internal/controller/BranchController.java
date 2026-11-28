package lk.serveflow.tenancy.internal.controller;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lk.serveflow.shared.Uuids;
import lk.serveflow.shared.web.ClientIp;
import lk.serveflow.tenancy.api.BranchNotFoundException;
import lk.serveflow.tenancy.internal.dto.BranchResponse;
import lk.serveflow.tenancy.internal.dto.CreateBranchRequest;
import lk.serveflow.tenancy.internal.dto.UpdateBranchRequest;
import lk.serveflow.tenancy.internal.service.BranchService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Branches (FR-006, FR-012, FR-013, FR-073, BR-004, issues #16, #29). The {@code tenantId} path variable is bound
 * only for the OpenAPI description: the tenant used everywhere is the one in the tenant context,
 * resolved from the same path segment by {@link TenantContextInterceptor}.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/branches")
@Tag(name = "Branches")
class BranchController {

    private static final String TENANT_ERRORS_403 =
        "ACCOUNT_INACTIVE, MEMBERSHIP_INACTIVE or TENANT_SUSPENDED (BR-031)";
    private static final String TENANT_ERRORS_404 =
        "TENANT_NOT_FOUND: malformed tenant id, unknown tenant, or not a member (same body in every case)";

    private final BranchService branchService;

    BranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping
    @Operation(summary = "List branches (FR-006, BR-004)",
        description = "Any member. Returns only the branches the caller can access: all of them for OWNER and "
            + "all-branches members, otherwise the assigned branches. Ordered by name.")
    @ApiResponse(responseCode = "200", description = "The accessible branches")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = TENANT_ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    List<BranchResponse> list(@Parameter(description = "Tenant id") @PathVariable UUID tenantId) {
        return branchService.list();
    }

    @GetMapping("/{branchId}")
    @Operation(summary = "Get a branch (FR-006, BR-004)", description = "Members assigned to the branch, "
        + "OWNER and all-branches members.")
    @ApiResponse(responseCode = "200", description = "The branch")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "BRANCH_FORBIDDEN (a branch of this tenant the caller is not "
        + "assigned to), or " + TENANT_ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "BRANCH_NOT_FOUND (unknown, malformed or another tenant's "
        + "branch), or " + TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    BranchResponse get(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                       @Parameter(description = "Branch id", schema = @Schema(type = "string", format = "uuid"))
                       @PathVariable String branchId) {
        return branchService.get(Uuids.parse(branchId).orElseThrow(BranchNotFoundException::new));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a branch (FR-012, FR-013)",
        description = "OWNER only (SRS 2.5). The code is trimmed and upper-cased and must be unique in the tenant. "
            + "timezone defaults to the tenant's (BR-017); rates default to 0. Writes a BRANCH_CREATED audit entry.")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (with per-field errors) or MALFORMED_REQUEST",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "FORBIDDEN (not an OWNER), or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "RESTAURANT_NOT_FOUND (unknown or another tenant's restaurant), "
        + "or " + TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "BRANCH_CODE_TAKEN", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    BranchResponse create(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                          @Valid @RequestBody CreateBranchRequest request, HttpServletRequest http) {
        return branchService.create(request, ClientIp.of(http));
    }

    @PatchMapping(path = "/{branchId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Edit a branch (FR-012, FR-013, FR-073)",
        description = "OWNER: every field. MANAGER assigned to the branch: only the operational settings "
            + "serviceChargeRate, taxRate, qrOrderingEnabled and qrAutoAccept (SRS 2.5); a request with any other "
            + "field is refused with BRANCH_FIELD_FORBIDDEN and nothing is changed. Every field is optional: an "
            + "absent field is unchanged; null clears address, phone and email and is rejected for the other "
            + "fields. The code is trimmed and upper-cased and must stay unique in the tenant; the restaurant "
            + "never changes. Setting status INACTIVE is refused while the branch has open orders. "
            + "Rate changes apply only to orders created afterwards: existing orders keep the rates they "
            + "were created with (BR-027). Writes a BRANCH_SETTINGS_CHANGED audit entry listing only the changed "
            + "fields with old and new values; a request that changes nothing returns the current values and "
            + "writes none.")
    @ApiResponse(responseCode = "200", description = "The branch after the change")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (with per-field errors, also for null "
        + "and unknown fields such as restaurantId) or MALFORMED_REQUEST",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "FORBIDDEN (not an OWNER or MANAGER), BRANCH_FORBIDDEN (a "
        + "branch of this tenant the caller is not assigned to), BRANCH_FIELD_FORBIDDEN (a MANAGER sent an "
        + "OWNER-only field), or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "BRANCH_NOT_FOUND (unknown, malformed or another tenant's "
        + "branch), or " + TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "BRANCH_CODE_TAKEN, or BRANCH_HAS_OPEN_ORDERS when setting "
        + "INACTIVE", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    BranchResponse update(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                          @Parameter(description = "Branch id", schema = @Schema(type = "string", format = "uuid"))
                          @PathVariable String branchId,
                          @Valid @RequestBody UpdateBranchRequest request, HttpServletRequest http) {
        return branchService.update(Uuids.parse(branchId).orElseThrow(BranchNotFoundException::new), request,
            ClientIp.of(http));
    }
}
