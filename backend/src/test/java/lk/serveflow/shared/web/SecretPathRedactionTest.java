package lk.serveflow.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Tokens in request paths never appear in problem details (NFR-008, issues #30, #31). */
class SecretPathRedactionTest {

    @Test
    void redactsTheTokenSegmentOfSecretPaths() {
        assertThat(GlobalExceptionHandler.redactedPath("/api/v1/invitations/AbC-123_x"))
            .isEqualTo("/api/v1/invitations/REDACTED");
        assertThat(GlobalExceptionHandler.redactedPath("/api/v1/invitations/AbC-123_x/accept"))
            .isEqualTo("/api/v1/invitations/REDACTED/accept");
        assertThat(GlobalExceptionHandler.redactedPath("/api/v1/auth/password-reset/AbC"))
            .isEqualTo("/api/v1/auth/password-reset/REDACTED");
    }

    @Test
    void leavesOtherPathsAlone() {
        assertThat(GlobalExceptionHandler.redactedPath("/api/v1/tenants/t1/invitations/i1/resend"))
            .isEqualTo("/api/v1/tenants/t1/invitations/i1/resend");
        assertThat(GlobalExceptionHandler.redactedPath("/api/v1/me")).isEqualTo("/api/v1/me");
        assertThat(GlobalExceptionHandler.redactedPath(null)).isNull();
    }
}
