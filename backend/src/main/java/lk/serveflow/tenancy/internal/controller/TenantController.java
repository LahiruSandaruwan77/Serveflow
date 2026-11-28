package lk.serveflow.tenancy.internal.controller;

import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lk.serveflow.shared.web.ClientIp;
import lk.serveflow.tenancy.internal.dto.TenantResponse;
import lk.serveflow.tenancy.internal.dto.UpdateTenantRequest;
import lk.serveflow.tenancy.internal.service.TenantService;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tenant settings (FR-010, FR-072, BR-017, issue #29). As in {@link BranchController}, {@code tenantId}
 * is bound only for the OpenAPI description; the tenant comes from the tenant context.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}")
@Tag(name = "Tenants")
class TenantController {

    private static final String TENANT_ERRORS_403 =
        "ACCOUNT_INACTIVE, MEMBERSHIP_INACTIVE or TENANT_SUSPENDED (BR-031)";
    private static final String TENANT_ERRORS_404 =
        "TENANT_NOT_FOUND: malformed tenant id, unknown tenant, or not a member (same body in every case)";

    private final TenantService tenantService;

    TenantController(TenantService tenantService) {
        this.tenantService = tenantService;
    }

    @GetMapping
    @Operation(summary = "Get the tenant (FR-010)", description = "Any member. currencyLocked is true once the "
        + "tenant has orders; the currency can then no longer change (FR-072).")
    @ApiResponse(responseCode = "200", description = "The tenant")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = TENANT_ERRORS_403, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    TenantResponse get(@Parameter(description = "Tenant id") @PathVariable UUID tenantId) {
        return tenantService.get();
    }

    @PatchMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Edit tenant settings (FR-072)",
        description = "OWNER only (SRS 2.5). Every field is optional: an absent field is unchanged, and none of "
            + "them may be null. The slug never changes. The currency cannot change once the tenant has orders; "
            + "sending the current currency is not a change. A new timezone becomes the default for branches "
            + "created later; existing branches keep theirs (BR-017). Writes a TENANT_SETTINGS_CHANGED audit "
            + "entry listing only the changed fields with old and new values; a request that changes nothing "
            + "returns the current values and writes none.")
    @ApiResponse(responseCode = "200", description = "The tenant after the change")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (with per-field errors, also for null "
        + "and unknown fields) or MALFORMED_REQUEST",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "FORBIDDEN (not an OWNER), or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "CURRENCY_LOCKED: the tenant has orders (FR-072)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    TenantResponse update(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                          @Valid @RequestBody UpdateTenantRequest request, HttpServletRequest http) {
        return tenantService.update(request, ClientIp.of(http));
    }
}
