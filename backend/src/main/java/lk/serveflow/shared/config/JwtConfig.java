package lk.serveflow.shared.config;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Signs and validates the access token (ADR-03): HS256 with the {@code JWT_SECRET} key, issuer
 * {@value #ISSUER}.
 *
 * <p>The application refuses to start when the secret is missing or shorter than
 * {@value #MIN_SECRET_BYTES} bytes. No real secret is committed: {@code application-dev.yml} and the
 * test configuration supply clearly-marked development secrets.
 *
 * <p>Validation pins the algorithm (so {@code alg: none} and RS/HS confusion are rejected), checks
 * the signature, the issuer, and {@code exp} against the {@link Clock} bean, and requires {@code exp}
 * and {@code sub}.
 */
@Configuration
public class JwtConfig {

    public static final String ISSUER = "serveflow";
    static final int MIN_SECRET_BYTES = 32;

    /** Tolerance for small clock differences between application instances. */
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(60);

    @Bean
    SecretKey jwtSigningKey(ServeflowProperties properties) {
        String secret = properties.auth().jwtSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            // Never include the value itself in the message.
            throw new IllegalStateException("JWT_SECRET (serveflow.auth.jwt-secret) must be set to at least "
                + MIN_SECRET_BYTES + " bytes, e.g. the output of `openssl rand -base64 48`.");
        }
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSigningKey).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSigningKey, Clock clock) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey)
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
        JwtTimestampValidator timestamps = new JwtTimestampValidator(CLOCK_SKEW);
        timestamps.setClock(clock);
        timestamps.setAllowEmptyExpiryClaim(false);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            timestamps,
            new JwtIssuerValidator(ISSUER),
            new JwtClaimValidator<Object>(JwtClaimNames.EXP, Objects::nonNull),
            new JwtClaimValidator<Object>(JwtClaimNames.SUB, Objects::nonNull)));
        return decoder;
    }
}
