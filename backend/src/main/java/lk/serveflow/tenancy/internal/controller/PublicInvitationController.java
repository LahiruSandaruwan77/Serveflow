package lk.serveflow.tenancy.internal.controller;

import java.security.Principal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lk.serveflow.identity.api.CurrentUser;
import lk.serveflow.shared.web.ClientIp;
import lk.serveflow.tenancy.internal.dto.AcceptInvitationRequest;
import lk.serveflow.tenancy.internal.dto.AcceptInvitationResponse;
import lk.serveflow.tenancy.internal.dto.InvitationPreviewResponse;
import lk.serveflow.tenancy.internal.service.InvitationRedemptionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff invitations, invitee side (FR-074, BR-036, UC-10): {@code GET /api/v1/invitations/{token}}
 * and {@code POST /api/v1/invitations/{token}/accept}. Public: the token in the link is the
 * credential, so error bodies never repeat it ({@code instance} is redacted).
 *
 * <p>Accept reads an access token when one is sent ({@code SecurityConfig.TOKEN_OPTIONAL_PATHS}): no
 * token means a new account, a valid one means the logged-in user joins, and an invalid one is 401.
 */
@RestController
@RequestMapping("/api/v1/invitations")
@Tag(name = "Staff invitations")
class PublicInvitationController {

    private static final String TOKEN = "The token from the invitation link";

    private final InvitationRedemptionService redemptionService;
    private final CurrentUser currentUser;

    PublicInvitationController(InvitationRedemptionService redemptionService, CurrentUser currentUser) {
        this.redemptionService = redemptionService;
        this.currentUser = currentUser;
    }

    @GetMapping("/{token}")
    @Operation(summary = "Preview an invitation (FR-074)",
        description = "Public; any Authorization header is ignored. Shows the business, email and role, and whether "
            + "the email already has an account: if it does, the invitee logs in and accepts with their access "
            + "token; otherwise they set a password. Changes nothing.")
    @ApiResponse(responseCode = "200", description = "The invitation")
    @ApiResponse(responseCode = "403", description = "TENANT_SUSPENDED", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "INVITATION_NOT_FOUND: unknown or malformed token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "410", description = "INVITATION_NOT_ACTIVE (accepted, revoked or replaced) or "
        + "INVITATION_EXPIRED (more than 72 hours old)", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    InvitationPreviewResponse preview(@Parameter(description = TOKEN) @PathVariable String token) {
        return redemptionService.preview(token);
    }

    @PostMapping("/{token}/accept")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Accept an invitation (FR-074, UC-10)",
        description = "Without an access token: creates the account (body required: fullName, password of 8+ "
            + "characters and at most 72 UTF-8 bytes, optional phone) and joins the business; if the email already "
            + "has an account the response is ACCOUNT_EXISTS_LOGIN_REQUIRED and the invitee must log in first. "
            + "With an access token: the logged-in user, whose email must be the invitation's, joins; the body is "
            + "ignored. A user whose membership in this business was deactivated is reactivated with the invited "
            + "role and branches. Accepting never logs anyone in. Writes INVITATION_ACCEPTED and "
            + "MEMBERSHIP_CREATED (or MEMBERSHIP_REACTIVATED) audit entries.")
    @ApiResponse(responseCode = "201", description = "Joined; the tenant to open after logging in")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (with per-field errors) or MALFORMED_REQUEST "
        + "(no body) for a new account; the invitation stays usable",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: an access token was sent but is expired or "
        + "invalid", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "INVITATION_EMAIL_MISMATCH (logged in as someone else), "
        + "ACCOUNT_INACTIVE or TENANT_SUSPENDED", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "INVITATION_NOT_FOUND: unknown or malformed token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "ACCOUNT_EXISTS_LOGIN_REQUIRED (no access token, but the email "
        + "has an account; nothing is changed) or ALREADY_A_MEMBER (the logged-in user is already an active "
        + "member; the invitation stays pending)", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "410", description = "INVITATION_NOT_ACTIVE (accepted, revoked or replaced) or "
        + "INVITATION_EXPIRED (more than 72 hours old)", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "BRANCH_NO_LONGER_ACTIVE: a branch of the invitation was "
        + "deactivated; ask for a new invitation", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    AcceptInvitationResponse accept(@Parameter(description = TOKEN) @PathVariable String token,
                                    @RequestBody(required = false) AcceptInvitationRequest body,
                                    Principal principal, HttpServletRequest http) {
        // Anonymous requests have no principal; a sent token was validated by the security filters.
        UUID callerUserId = principal == null ? null : currentUser.id();
        return redemptionService.accept(token, callerUserId, body, ClientIp.of(http));
    }
}
