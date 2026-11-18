package lk.serveflow.identity.internal.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import lk.serveflow.shared.config.JwtConfig;
import lk.serveflow.shared.config.ServeflowProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Issues the short-lived access token (ADR-03, NFR-006). Claims are only {@code sub} (user id),
 * {@code iss}, {@code iat}, {@code exp} and {@code jti}: no roles, tenant ids or email, so
 * permission changes take effect without waiting for the token to expire.
 */
@Component
class AccessTokenIssuer {

    private final JwtEncoder encoder;
    private final Clock clock;
    private final Duration ttl;

    AccessTokenIssuer(JwtEncoder encoder, Clock clock, ServeflowProperties properties) {
        this.encoder = encoder;
        this.clock = clock;
        this.ttl = properties.auth().accessTokenTtl();
    }

    String issue(UUID userId) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .subject(userId.toString())
            .issuer(JwtConfig.ISSUER)
            .issuedAt(now)
            .expiresAt(now.plus(ttl))
            .id(UUID.randomUUID().toString())
            .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    long ttlSeconds() {
        return ttl.toSeconds();
    }
}
