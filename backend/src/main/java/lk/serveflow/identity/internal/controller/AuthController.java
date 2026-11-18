package lk.serveflow.identity.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lk.serveflow.identity.internal.dto.LoginRequest;
import lk.serveflow.identity.internal.dto.TokenResponse;
import lk.serveflow.identity.internal.service.AuthService;
import lk.serveflow.shared.exception.ServeflowException;
import lk.serveflow.shared.web.ClientIp;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login, refresh and logout (FR-001, FR-002, FR-069, ADR-03, issue #15). The access token is in the
 * response body; the refresh token only ever travels in the {@code sf_refresh} cookie.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth")
class AuthController {

    private final AuthService authService;
    private final RefreshCookie refreshCookie;

    AuthController(AuthService authService, RefreshCookie refreshCookie) {
        this.authService = authService;
        this.refreshCookie = refreshCookie;
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Log in (FR-001)",
        description = "Returns a 15-minute access token and sets the sf_refresh cookie (14 days).")
    @ApiResponse(responseCode = "200", description = "Logged in; Set-Cookie: sf_refresh")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED or MALFORMED_REQUEST", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "INVALID_CREDENTIALS (unknown email or wrong password)",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "ACCOUNT_INACTIVE", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429", description = "TOO_MANY_ATTEMPTS, with Retry-After in seconds",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        AuthService.Session session = authService.login(
            request.email(), request.password(), ClientIp.of(http), http.getHeader(HttpHeaders.USER_AGENT));
        return withSession(session);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate the refresh token (FR-069)",
        description = "Uses the sf_refresh cookie. Returns a new access token and a new cookie; the old cookie "
            + "stops working. Reusing an old cookie revokes the whole session.")
    @Parameter(in = ParameterIn.COOKIE, name = RefreshCookie.NAME, required = true, schema = @Schema(type = "string"))
    @ApiResponse(responseCode = "200", description = "Rotated; Set-Cookie: sf_refresh")
    @ApiResponse(responseCode = "401", description = "INVALID_REFRESH_TOKEN; the cookie is cleared",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "ACCOUNT_INACTIVE; the cookie is cleared", content = @Content(
        mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<TokenResponse> refresh(
            @Parameter(hidden = true) @CookieValue(name = RefreshCookie.NAME, required = false) String token,
            HttpServletRequest http) {
        try {
            return withSession(authService.refresh(token, ClientIp.of(http), http.getHeader(HttpHeaders.USER_AGENT)));
        } catch (ServeflowException ex) {
            // The session is over either way: tell the browser to drop the dead cookie.
            throw ex.withHeader(HttpHeaders.SET_COOKIE, refreshCookie.clear());
        }
    }

    @PostMapping("/logout")
    @Operation(summary = "Log out (FR-002)",
        description = "Revokes the session behind the sf_refresh cookie and clears the cookie. Always 204.")
    @Parameter(in = ParameterIn.COOKIE, name = RefreshCookie.NAME, schema = @Schema(type = "string"))
    @ApiResponse(responseCode = "204", description = "Logged out (also when there was no valid cookie)")
    ResponseEntity<Void> logout(
            @Parameter(hidden = true) @CookieValue(name = RefreshCookie.NAME, required = false) String token) {
        authService.logout(token);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, refreshCookie.clear()).build();
    }

    private ResponseEntity<TokenResponse> withSession(AuthService.Session session) {
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, refreshCookie.issue(session.refreshToken(), session.refreshTokenTtl()))
            .body(TokenResponse.bearer(session.accessToken(), session.accessTokenTtlSeconds()));
    }
}
