package lk.serveflow.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import javax.crypto.spec.SecretKeySpec;

import lk.serveflow.AuthIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Access-token validation on a protected endpoint ({@code GET /me}): every bad token gets the same
 * 401 {@code UNAUTHORIZED} problem detail (FR-003, NFR-006, ADR-03, ADR-13, issue #15).
 */
class AccessTokenValidationTest extends AuthIntegrationTest {

    private static final String EMAIL = "nimal@example.lk";

    @Autowired
    JwtEncoder jwtEncoder;

    private UUID userId;
    private String expectedBody;

    @BeforeEach
    void createUserAndCaptureTheReferenceResponse() throws Exception {
        userId = createUser(EMAIL);
        expectedBody = me(null).andReturn().getResponse().getContentAsString();
    }

    @Test
    void validTokenIsAccepted() throws Exception {
        me(login(EMAIL).accessToken()).andExpect(status().isOk());
    }

    @Test
    void missingTokenGetsProblemDetails() throws Exception {
        expectUnauthorized(me(null));
        assertThat(JSON.readTree(expectedBody).get("status").asInt()).isEqualTo(401);
        assertThat(JSON.readTree(expectedBody).get("instance").asString()).isEqualTo(ME);
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        String token = login(EMAIL).accessToken();

        clock.advance(Duration.ofMinutes(14));
        me(token).andExpect(status().isOk());

        clock.advance(Duration.ofMinutes(3));   // 17 min: past exp plus the 60 s clock skew
        expectUnauthorized(me(token));
    }

    @Test
    void tamperedPayloadIsRejected() throws Exception {
        String[] parts = login(EMAIL).accessToken().split("\\.");
        String otherSubject = jwtPayload(parts[1]).replace(userId.toString(), UUID.randomUUID().toString());
        String tampered = parts[0] + "." + base64Url(otherSubject) + "." + parts[2];

        expectUnauthorized(me(tampered));
    }

    @Test
    void tamperedSignatureIsRejected() throws Exception {
        String[] parts = login(EMAIL).accessToken().split("\\.");
        char[] signature = parts[2].toCharArray();
        signature[10] = signature[10] == 'A' ? 'B' : 'A';
        expectUnauthorized(me(parts[0] + "." + parts[1] + "." + new String(signature)));
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        byte[] otherKey = "another-secret-that-is-at-least-32-bytes-long".getBytes(StandardCharsets.UTF_8);
        JwtEncoder other = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(otherKey, "HmacSHA256"))
            .algorithm(MacAlgorithm.HS256).build();
        expectUnauthorized(me(encode(other, claims().build())));
    }

    @Test
    void wrongIssuerIsRejected() throws Exception {
        expectUnauthorized(me(encode(jwtEncoder, claims().issuer("someone-else").build())));
    }

    @Test
    void tokenWithoutExpiryIsRejected() throws Exception {
        Instant now = clock.instant();
        JwtClaimsSet noExp = JwtClaimsSet.builder()
            .subject(userId.toString()).issuer(JwtConfig.ISSUER).issuedAt(now).id(UUID.randomUUID().toString()).build();
        expectUnauthorized(me(encode(jwtEncoder, noExp)));
    }

    @Test
    void unsignedTokenIsRejected() throws Exception {
        String header = base64Url("{\"alg\":\"none\",\"typ\":\"JWT\"}");
        String payload = base64Url("{\"sub\":\"" + userId + "\",\"iss\":\"serveflow\",\"exp\":"
            + clock.instant().plusSeconds(600).getEpochSecond() + "}");
        expectUnauthorized(me(header + "." + payload + "."));
    }

    @Test
    void garbageAndNonBearerAuthorizationAreRejected() throws Exception {
        expectUnauthorized(me("not-a-jwt"));
        expectUnauthorized(mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, "Basic bmltYWw6cGFzc3dvcmQ=")));
    }

    @Test
    void handBuiltValidClaimsAreAccepted() throws Exception {
        // Control for the cases above: the hand-built claims are valid when nothing is wrong with them.
        me(encode(jwtEncoder, claims().build())).andExpect(status().isOk());
    }

    @Test
    void unknownProtectedPathWithoutATokenIs401NotA404() throws Exception {
        mvc.perform(get("/api/v1/does-not-exist"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private void expectUnauthorized(ResultActions actions) throws Exception {
        actions
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
            .andExpect(content().json(expectedBody, JsonCompareMode.STRICT));
    }

    private JwtClaimsSet.Builder claims() {
        Instant now = clock.instant();
        return JwtClaimsSet.builder()
            .subject(userId.toString())
            .issuer(JwtConfig.ISSUER)
            .issuedAt(now)
            .expiresAt(now.plus(Duration.ofMinutes(15)))
            .id(UUID.randomUUID().toString());
    }

    private static String encode(JwtEncoder encoder, JwtClaimsSet claims) {
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
    }

    private static String jwtPayload(String part) {
        return new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8);
    }

    private static String base64Url(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
