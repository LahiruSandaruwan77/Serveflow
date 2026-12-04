package lk.serveflow.identity.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lk.serveflow.identity.api.CurrentUser;
import lk.serveflow.identity.internal.dto.ChangePasswordRequest;
import lk.serveflow.identity.internal.dto.TokenResponse;
import lk.serveflow.identity.internal.service.AuthService;
import lk.serveflow.identity.internal.service.PasswordService;
import lk.serveflow.shared.web.ClientIp;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/v1/me/password} (FR-071, issue #30). Allowed while {@code must_change_password}
 * is set: it is not a tenant path, so the forced-change check does not apply.
 *
 * <p>The request never carries the {@code sf_refresh} cookie ({@code Path=/api/v1/auth}), so the new
 * session is started from scratch: every old refresh token is revoked and a new cookie is set.
 */
@RestController
@RequestMapping("/api/v1/me/password")
@Tag(name = "Auth")
class PasswordChangeController {

    private final CurrentUser currentUser;
    private final PasswordService passwordService;
    private final RefreshCookie refreshCookie;

    PasswordChangeController(CurrentUser currentUser, PasswordService passwordService, RefreshCookie refreshCookie) {
        this.currentUser = currentUser;
        this.passwordService = passwordService;
        this.refreshCookie = refreshCookie;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Change own password (FR-071)",
        description = "Verifies the current password and sets a new one (8+ characters, at most 72 UTF-8 bytes). "
            + "Clears must_change_password, ends every other session of the user, and returns a new access token "
            + "and sf_refresh cookie for this one. 5 wrong current passwords within 15 minutes block changes for "
            + "15 minutes; this does not affect login.")
    @ApiResponse(responseCode = "200", description = "Changed; a new access token, and Set-Cookie: sf_refresh")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED or MALFORMED_REQUEST", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED: missing, expired or invalid access token",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "ACCOUNT_INACTIVE", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "CURRENT_PASSWORD_INCORRECT or PASSWORD_UNCHANGED",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429", description = "TOO_MANY_ATTEMPTS, with Retry-After in seconds",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<TokenResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                                 HttpServletRequest http) {
        AuthService.Session session = passwordService.changePassword(currentUser.id(), request.currentPassword(),
            request.newPassword(), ClientIp.of(http), http.getHeader(HttpHeaders.USER_AGENT));
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, refreshCookie.issue(session.refreshToken(), session.refreshTokenTtl()))
            .body(TokenResponse.bearer(session.accessToken(), session.accessTokenTtlSeconds()));
    }
}
