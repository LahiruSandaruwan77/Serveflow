package lk.serveflow.identity.internal.dto;

/**
 * Login and refresh response (issue #15): {@code { "accessToken": "eyJ…", "tokenType": "Bearer",
 * "expiresIn": 900 }}. The refresh token is only in the {@code sf_refresh} cookie, never in the body.
 *
 * @param expiresIn access-token lifetime in seconds
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {

    public static TokenResponse bearer(String accessToken, long expiresIn) {
        return new TokenResponse(accessToken, "Bearer", expiresIn);
    }

    @Override
    public String toString() {
        return "TokenResponse[accessToken=[REDACTED], tokenType=" + tokenType + ", expiresIn=" + expiresIn + "]";
    }
}
