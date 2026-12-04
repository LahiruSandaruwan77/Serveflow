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
import lk.serveflow.shared.Uuids;
import lk.serveflow.shared.web.ClientIp;
import lk.serveflow.shared.web.PageResponse;
import lk.serveflow.tenancy.internal.dto.InvitationListItem;
import lk.serveflow.tenancy.internal.dto.InvitationResponse;
import lk.serveflow.tenancy.internal.dto.IssueInvitationRequest;
import lk.serveflow.tenancy.internal.exception.InvitationNotFoundException;
import lk.serveflow.tenancy.internal.service.InvitationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff invitations, inviter side (FR-015–FR-017, FR-074, BR-036, UC-10). The {@code tenantId} path
 * variable is bound only for the OpenAPI description: the tenant used is the one in the tenant
 * context, resolved from the same path segment by {@link TenantContextInterceptor}.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/invitations")
@Tag(name = "Staff invitations")
class InvitationController {

    private static final String TENANT_ERRORS_403 =
        "ACCOUNT_INACTIVE, PASSWORD_CHANGE_REQUIRED, MEMBERSHIP_INACTIVE or TENANT_SUSPENDED (BR-031)";
    private static final String TENANT_ERRORS_404 =
        "TENANT_NOT_FOUND: malformed tenant id, unknown tenant, or not a member (same body in every case)";
    private static final String WHO = "OWNER: any invitation. MANAGER: only CASHIER and KITCHEN_STAFF invitations "
        + "whose branches all lie within the manager's own (all-branches invitations only if the manager has all "
        + "branches) (SRS 2.5). ";

    private final InvitationService invitationService;

    InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Invite a staff member (FR-074, UC-10)",
        description = "OWNER may invite any role; an OWNER invitation always has all branches. MANAGER may invite "
            + "only CASHIER and KITCHEN_STAFF, only into branches they can access, and with allBranches only if "
            + "their own membership has it (SRS 2.5). When allBranches is false, branchIds must list at least one "
            + "active branch of the tenant, without duplicates; when it is true (or the role is OWNER), branchIds "
            + "is ignored. The email is trimmed and compared case-insensitively. The invitation is valid for 72 "
            + "hours. A PENDING invitation for the same email that has expired is marked EXPIRED and replaced. "
            + "The response's inviteUrl is the only time the link is shown: share it with the invitee (it is "
            + "also emailed when email delivery is configured). Writes an INVITATION_ISSUED audit entry.")
    @ApiResponse(responseCode = "201", description = "Issued; contains inviteUrl")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (with per-field errors: bad email, unknown "
        + "role, no or duplicate branchIds when allBranches is false, unknown fields) or MALFORMED_REQUEST",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "FORBIDDEN (CASHIER or KITCHEN_STAFF), ROLE_NOT_ALLOWED (a "
        + "MANAGER inviting an OWNER or MANAGER), BRANCH_FORBIDDEN (a branch, or all branches, beyond the "
        + "caller's own), or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "ALREADY_A_MEMBER (the email has an ACTIVE membership in the "
        + "tenant) or INVITATION_PENDING (a usable invitation for the email exists; resend it instead)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "BRANCH_NOT_FOUND: a branch id is unknown, inactive or "
        + "another tenant's (not distinguished)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    InvitationResponse issue(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                             @Valid @RequestBody IssueInvitationRequest request, HttpServletRequest http) {
        return invitationService.issue(request, ClientIp.of(http));
    }

    @GetMapping
    @Operation(summary = "List invitations (FR-074)",
        description = WHO + "status is the effective status: a PENDING invitation past its expiry is listed and "
            + "filtered as EXPIRED (BR-036). Never contains a link or token. Paged: page is 0-based (default 0), "
            + "size 1–100 (default 20), sort is createdAt, email or expiresAt, optionally with ,asc or ,desc "
            + "(default createdAt,desc).")
    @ApiResponse(responseCode = "200", description = "One page of invitations")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED: unknown status, or invalid page, size or "
        + "sort (errors names each parameter)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "FORBIDDEN (CASHIER or KITCHEN_STAFF), or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    PageResponse<InvitationListItem> list(
            @Parameter(description = "Tenant id") @PathVariable UUID tenantId,
            @Parameter(description = "PENDING, ACCEPTED, REVOKED or EXPIRED; all when absent")
            @RequestParam(required = false) String status,
            @Parameter(description = "0-based page number", schema = @Schema(type = "integer", defaultValue = "0"))
            @RequestParam(required = false) String page,
            @Parameter(description = "Page size, 1–100", schema = @Schema(type = "integer", defaultValue = "20"))
            @RequestParam(required = false) String size,
            @Parameter(description = "createdAt, email or expiresAt, optionally followed by ,asc or ,desc",
                schema = @Schema(type = "string", defaultValue = "createdAt,desc"))
            @RequestParam(required = false) String sort) {
        return invitationService.list(status, page, size, sort);
    }

    @PostMapping("/{invitationId}/resend")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Resend an invitation (BR-036)",
        description = WHO + "Replaces a PENDING invitation with a new one (new id, new link, new 72 hours, same "
            + "email, role and branches). The old link stops working: the old invitation becomes REVOKED, or "
            + "EXPIRED if it had already expired. The response's inviteUrl is the new link. Writes an "
            + "INVITATION_RESENT audit entry naming the replaced invitation.")
    @ApiResponse(responseCode = "201", description = "The new invitation; contains inviteUrl")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "FORBIDDEN (CASHIER or KITCHEN_STAFF), INVITATION_OUT_OF_SCOPE "
        + "(a MANAGER acting on an invitation they could not have issued), or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "INVITATION_NOT_FOUND (unknown, malformed or another tenant's "
        + "invitation id), or " + TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "INVITATION_NOT_PENDING: the invitation was accepted, revoked "
        + "or already replaced", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    InvitationResponse resend(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                              @Parameter(description = "Invitation id", schema = @Schema(type = "string", format = "uuid"))
                              @PathVariable String invitationId, HttpServletRequest http) {
        return invitationService.resend(Uuids.parse(invitationId).orElseThrow(InvitationNotFoundException::new),
            ClientIp.of(http));
    }

    @PostMapping("/{invitationId}/revoke")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoke an invitation (BR-036)",
        description = WHO + "Revokes a usable invitation so its link stops working. Writes an INVITATION_REVOKED "
            + "audit entry.")
    @ApiResponse(responseCode = "204", description = "Revoked")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "FORBIDDEN (CASHIER or KITCHEN_STAFF), INVITATION_OUT_OF_SCOPE "
        + "(a MANAGER acting on an invitation they could not have issued), or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "INVITATION_NOT_FOUND (unknown, malformed or another tenant's "
        + "invitation id), or " + TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "INVITATION_NOT_PENDING: the invitation was accepted, revoked "
        + "or has expired", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    void revoke(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                @Parameter(description = "Invitation id", schema = @Schema(type = "string", format = "uuid"))
                @PathVariable String invitationId, HttpServletRequest http) {
        invitationService.revoke(Uuids.parse(invitationId).orElseThrow(InvitationNotFoundException::new),
            ClientIp.of(http));
    }
}
