package lk.serveflow.identity.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lk.serveflow.identity.internal.dto.ResetPasswordRequest;
import lk.serveflow.identity.internal.service.PasswordService;
import lk.serveflow.shared.web.ClientIp;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/v1/auth/password-reset/{token}} (FR-075, issue #30). Public: the link itself is
 * the credential. Links are issued through {@code identity.api.PasswordResetService}.
 */
@RestController
@RequestMapping("/api/v1/auth/password-reset")
@Tag(name = "Auth")
class PasswordResetController {

    private final PasswordService passwordService;

    PasswordResetController(PasswordService passwordService) {
        this.passwordService = passwordService;
    }

    @PostMapping(path = "/{token}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Set a new password with a reset link (FR-075)",
        description = "Sets the password (8+ characters, at most 72 UTF-8 bytes), clears must_change_password, "
            + "uses up the link and ends every session of the user. Does not log in. A request that fails "
            + "validation does not use up the link.")
    @ApiResponse(responseCode = "204", description = "Password set; log in with it")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED or MALFORMED_REQUEST; the link still works",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "410", description = "RESET_LINK_INVALID: malformed, unknown, expired, used or "
        + "revoked link, or an inactive user; the same body in every case",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<Void> resetPassword(
            @Parameter(description = "The token from the reset link") @PathVariable String token,
            @Valid @RequestBody ResetPasswordRequest request, HttpServletRequest http) {
        passwordService.redeemResetLink(token, request.newPassword(), ClientIp.of(http));
        return ResponseEntity.noContent().build();
    }
}
