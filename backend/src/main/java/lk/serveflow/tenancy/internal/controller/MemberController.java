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
import lk.serveflow.tenancy.internal.dto.MemberResponse;
import lk.serveflow.tenancy.internal.dto.PasswordResetLinkResponse;
import lk.serveflow.tenancy.internal.dto.UpdateMemberRequest;
import lk.serveflow.tenancy.internal.exception.MemberNotFoundException;
import lk.serveflow.tenancy.internal.service.MemberService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff members (FR-016–FR-019, FR-075, BR-003, BR-004, issue #32). The {@code tenantId} path
 * variable is bound only for the OpenAPI description: the tenant used is the one in the tenant
 * context, resolved from the same path segment by {@link TenantContextInterceptor}.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/members")
@Tag(name = "Staff members")
class MemberController {

    private static final String TENANT_ERRORS_403 =
        "ACCOUNT_INACTIVE, PASSWORD_CHANGE_REQUIRED, MEMBERSHIP_INACTIVE or TENANT_SUSPENDED (BR-031)";
    private static final String TENANT_ERRORS_404 =
        "TENANT_NOT_FOUND: malformed tenant id, unknown tenant, or not a member (same body in every case)";
    private static final String WHO = "OWNER: every member. MANAGER: only CASHIER and KITCHEN_STAFF members whose "
        + "branches all lie within the manager's own (all-branches members only if the manager has all branches) "
        + "(SRS 2.5). Nobody acts on their own membership. ";
    private static final String TARGET_ERRORS_403 = "FORBIDDEN (CASHIER or KITCHEN_STAFF), CANNOT_MODIFY_SELF (the "
        + "target is the caller), MEMBER_OUT_OF_SCOPE (a MANAGER acting on an OWNER, a MANAGER, or a member with "
        + "branches beyond their own)";
    private static final String MEMBER_ERRORS_404 = "MEMBER_NOT_FOUND (unknown, malformed or another tenant's "
        + "membership id), or " + TENANT_ERRORS_404;

    private final MemberService memberService;

    MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    @Operation(summary = "List staff members (FR-018)",
        description = WHO + "Inactive members are included. Filters: role, status, and branchId (members assigned "
            + "to that branch, and every all-branches member). Paged: page is 0-based (default 0), size 1–100 "
            + "(default 20), sort is fullName, email, role, status or lastLoginAt, optionally with ,asc or ,desc "
            + "(default fullName,asc); ties are ordered by membership id.")
    @ApiResponse(responseCode = "200", description = "One page of members")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED: unknown role or status, malformed branchId, "
        + "or invalid page, size or sort (errors names each parameter)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "FORBIDDEN (CASHIER or KITCHEN_STAFF), or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = TENANT_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    PageResponse<MemberResponse> list(
            @Parameter(description = "Tenant id") @PathVariable UUID tenantId,
            @Parameter(description = "OWNER, MANAGER, CASHIER or KITCHEN_STAFF; all when absent")
            @RequestParam(required = false) String role,
            @Parameter(description = "ACTIVE or INACTIVE; both when absent")
            @RequestParam(required = false) String status,
            @Parameter(description = "Branch id: members assigned to it, plus all-branches members",
                schema = @Schema(type = "string", format = "uuid"))
            @RequestParam(required = false) String branchId,
            @Parameter(description = "0-based page number", schema = @Schema(type = "integer", defaultValue = "0"))
            @RequestParam(required = false) String page,
            @Parameter(description = "Page size, 1–100", schema = @Schema(type = "integer", defaultValue = "20"))
            @RequestParam(required = false) String size,
            @Parameter(description = "fullName, email, role, status or lastLoginAt, optionally followed by ,asc or ,desc",
                schema = @Schema(type = "string", defaultValue = "fullName,asc"))
            @RequestParam(required = false) String sort) {
        return memberService.list(role, status, branchId, page, size, sort);
    }

    @PatchMapping(path = "/{membershipId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Change a member's role, branches or status (FR-016–FR-018)",
        description = WHO + "Every field is optional; an absent field is unchanged and an explicit null is "
            + "VALIDATION_FAILED. A MANAGER may set only CASHIER or KITCHEN_STAFF and only their own branches; the "
            + "rules apply to the member before and after the change. Role OWNER always has all branches (branchIds "
            + "is ignored). A member leaving OWNER, or switching allBranches from true to false, must get "
            + "allBranches true or at least one branch in the same request. branchIds replaces the whole set and "
            + "is ignored when allBranches is true. Deactivation applies from the member's next request and does "
            + "not affect their other tenants. The tenant always keeps at least one ACTIVE OWNER. A request that "
            + "changes nothing returns the member and writes no audit entry; otherwise one entry per kind of "
            + "change: MEMBERSHIP_ROLE_CHANGED, MEMBERSHIP_BRANCHES_CHANGED, MEMBERSHIP_DEACTIVATED, "
            + "MEMBERSHIP_ACTIVATED.")
    @ApiResponse(responseCode = "200", description = "The member after the change")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (with per-field errors: unknown role or "
        + "status, explicit null, duplicate branchIds, unknown fields) or MALFORMED_REQUEST",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = TARGET_ERRORS_403 + ", ROLE_NOT_ALLOWED (a MANAGER setting "
        + "OWNER or MANAGER), BRANCH_FORBIDDEN (a branch, or all branches, beyond the caller's own), or "
        + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = MEMBER_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "LAST_OWNER (the change would leave no ACTIVE OWNER) or "
        + "USER_ACCOUNT_INACTIVE (activating a member whose user account is inactive)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "BRANCH_ASSIGNMENT_REQUIRED (the member would have neither all "
        + "branches nor a branch) or BRANCH_NOT_FOUND (a branch id is unknown, inactive or another tenant's; not "
        + "distinguished)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    MemberResponse update(@Parameter(description = "Tenant id") @PathVariable UUID tenantId,
                          @Parameter(description = "Membership id", schema = @Schema(type = "string", format = "uuid"))
                          @PathVariable String membershipId,
                          @Valid @RequestBody UpdateMemberRequest request, HttpServletRequest http) {
        return memberService.update(parse(membershipId), request, ClientIp.of(http));
    }

    @PostMapping("/{membershipId}/password-reset")
    @Operation(summary = "Issue a password-reset link for a member (FR-075)",
        description = WHO + "The membership and the user account must be ACTIVE, and the user must not belong to "
            + "any other tenant (a new password would open those too). The link is single-use, valid for 24 "
            + "hours, and revokes the user's earlier unused links. resetUrl is shown only in this response "
            + "(Cache-Control: no-store): hand it to the member. Setting a password with it ends all their "
            + "sessions. Writes a PASSWORD_RESET_ISSUED audit entry, which never contains the link. To change "
            + "your own password use POST /api/v1/me/password.")
    @ApiResponse(responseCode = "201", description = "Issued; contains resetUrl and expiresAt")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = TARGET_ERRORS_403 + ", or " + TENANT_ERRORS_403,
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = MEMBER_ERRORS_404, content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "MEMBER_NOT_ACTIVE (the membership or the user account is "
        + "inactive) or USER_IN_MULTIPLE_TENANTS (the user also belongs to another tenant; nothing is issued)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<PasswordResetLinkResponse> issuePasswordReset(
            @Parameter(description = "Tenant id") @PathVariable UUID tenantId,
            @Parameter(description = "Membership id", schema = @Schema(type = "string", format = "uuid"))
            @PathVariable String membershipId, HttpServletRequest http) {
        PasswordResetLinkResponse link = memberService.issuePasswordReset(parse(membershipId), ClientIp.of(http));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(link);
    }

    private static UUID parse(String membershipId) {
        return Uuids.parse(membershipId).orElseThrow(MemberNotFoundException::new);
    }
}
