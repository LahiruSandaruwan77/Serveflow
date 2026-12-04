package lk.serveflow.identity.internal.service;

import java.net.InetAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.identity.api.AccountInactiveException;
import lk.serveflow.identity.api.IssuedResetLink;
import lk.serveflow.identity.api.PasswordResetService;
import lk.serveflow.identity.internal.model.PasswordResetToken;
import lk.serveflow.identity.internal.model.User;
import lk.serveflow.identity.internal.model.UserStatus;
import lk.serveflow.identity.internal.repository.PasswordResetTokenRepository;
import lk.serveflow.identity.internal.repository.UserRepository;
import lk.serveflow.shared.config.ServeflowProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issues password-reset links (FR-075). The token has the same format as a refresh token (256 bits
 * from {@code SecureRandom}, Base64URL without padding) and only its SHA-256 hash is stored. It is
 * valid for {@code serveflow.auth.password-reset-ttl} (24 hours, decision D5) and is redeemed with
 * {@link PasswordService#redeemResetLink}.
 */
@Service
@Transactional
class PasswordResetLinks implements PasswordResetService {

    static final String PASSWORD_RESET_ISSUED = "PASSWORD_RESET_ISSUED";

    private final UserRepository users;
    private final PasswordResetTokenRepository links;
    private final RefreshTokens refreshTokens;
    private final AuditLog auditLog;
    private final Clock clock;
    private final Duration ttl;

    PasswordResetLinks(UserRepository users, PasswordResetTokenRepository links, RefreshTokens refreshTokens,
                       AuditLog auditLog, Clock clock, ServeflowProperties properties) {
        this.users = users;
        this.links = links;
        this.refreshTokens = refreshTokens;
        this.auditLog = auditLog;
        this.clock = clock;
        this.ttl = properties.auth().passwordResetTtl();
    }

    @Override
    public IssuedResetLink issue(UUID tenantId, UUID issuedByUserId, UUID targetUserId, InetAddress clientIp) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(issuedByUserId, "issuedByUserId");
        Objects.requireNonNull(targetUserId, "targetUserId");

        User target = users.findById(targetUserId)
            .orElseThrow(() -> new IllegalArgumentException("No user with id " + targetUserId));
        if (target.getStatus() != UserStatus.ACTIVE) {
            throw new AccountInactiveException();
        }

        Instant now = clock.instant();
        links.revokeUnusedForUser(targetUserId, now);

        String rawToken = refreshTokens.newRawToken();
        // Microseconds, like timestamptz, so the returned expiry is exactly the stored one.
        Instant expiresAt = now.plus(ttl).truncatedTo(ChronoUnit.MICROS);
        PasswordResetToken link = links.save(
            new PasswordResetToken(targetUserId, RefreshTokens.hash(rawToken), issuedByUserId, expiresAt));

        // Never the token or its hash.
        auditLog.record(new AuditEvent(tenantId, issuedByUserId, PASSWORD_RESET_ISSUED, AuthService.ENTITY_TYPE,
            targetUserId, Map.of("targetUserId", targetUserId.toString(), "expiresAt", expiresAt.toString(),
                "resetLinkId", link.getId().toString()), clientIp));
        return new IssuedResetLink(rawToken, expiresAt);
    }
}
