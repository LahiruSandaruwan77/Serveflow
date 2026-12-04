package lk.serveflow.identity.internal.service;

import java.net.InetAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.identity.api.AccountInactiveException;
import lk.serveflow.identity.internal.exception.CurrentPasswordIncorrectException;
import lk.serveflow.identity.internal.exception.PasswordUnchangedException;
import lk.serveflow.identity.internal.exception.ResetLinkInvalidException;
import lk.serveflow.identity.internal.exception.TooManyAttemptsException;
import lk.serveflow.identity.internal.model.PasswordResetToken;
import lk.serveflow.identity.internal.model.User;
import lk.serveflow.identity.internal.model.UserStatus;
import lk.serveflow.identity.internal.repository.PasswordResetTokenRepository;
import lk.serveflow.identity.internal.repository.RefreshTokenRepository;
import lk.serveflow.identity.internal.repository.UserRepository;
import lk.serveflow.shared.exception.ServeflowException;
import lk.serveflow.shared.web.ProblemDetailsAuthenticationEntryPoint;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Setting a password: a user changing their own (FR-071) and redeeming a reset link (FR-075).
 *
 * <p>Both replace the hash, clear {@code must_change_password} and revoke every refresh-token family
 * of the user (ADR-03), so every other session ends. A change then starts a new family for the
 * caller's session; a reset does not log anyone in.
 *
 * <p>Same pattern as {@link AuthService}: BCrypt runs outside any transaction, each database step
 * runs in a {@link TransactionTemplate}, and errors are thrown after it has finished.
 */
@Service
public class PasswordService {

    public static final String PASSWORD_CHANGED = "PASSWORD_CHANGED";
    public static final String PASSWORD_RESET_COMPLETED = "PASSWORD_RESET_COMPLETED";
    /**
     * Throttle keys for password changes, so they never share a count with login (keyed by email):
     * wrong current passwords do not lock login, and failed logins do not block a change.
     */
    static final String THROTTLE_KEY_PREFIX = "pwchange:";

    private enum ChangeStatus { CHANGED, INACTIVE, STALE }

    private record ChangeResult(ChangeStatus status, AuthService.Session session) {
        static ChangeResult of(ChangeStatus status) {
            return new ChangeResult(status, null);
        }
    }

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository resetLinks;
    private final RefreshTokens refreshTokens;
    private final AccessTokenIssuer accessTokens;
    private final LoginThrottle throttle;
    private final PasswordEncoder passwordEncoder;
    private final AuditLog auditLog;
    private final TransactionTemplate tx;
    private final Clock clock;

    PasswordService(UserRepository users, RefreshTokenRepository refreshTokenRepository,
                    PasswordResetTokenRepository resetLinks, RefreshTokens refreshTokens,
                    AccessTokenIssuer accessTokens, LoginThrottle throttle, PasswordEncoder passwordEncoder,
                    AuditLog auditLog, PlatformTransactionManager transactionManager, Clock clock) {
        this.users = users;
        this.refreshTokenRepository = refreshTokenRepository;
        this.resetLinks = resetLinks;
        this.refreshTokens = refreshTokens;
        this.accessTokens = accessTokens;
        this.throttle = throttle;
        this.passwordEncoder = passwordEncoder;
        this.auditLog = auditLog;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    // ----------------------------------------------------------------- change

    /**
     * Changes the caller's password and returns a new session for this device (FR-071). Every
     * other session of the user is revoked.
     *
     * @throws AccountInactiveException          if the user is INACTIVE
     * @throws TooManyAttemptsException          after {@value LoginThrottle#MAX_FAILURES} wrong current
     *                                           passwords within 15 minutes, before any check
     * @throws CurrentPasswordIncorrectException if {@code currentPassword} is wrong
     * @throws PasswordUnchangedException        if {@code newPassword} equals the current password
     */
    public AuthService.Session changePassword(UUID userId, String currentPassword, String newPassword,
                                              InetAddress clientIp, String userAgent) {
        User user = users.findById(userId).orElseThrow(PasswordService::unauthenticated);
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AccountInactiveException();
        }

        String throttleKey = THROTTLE_KEY_PREFIX + userId;
        Optional<Duration> locked = throttle.lockedFor(throttleKey);
        if (locked.isPresent()) {
            throw TooManyAttemptsException.forPasswordChange(locked.get());
        }

        String verifiedHash = user.getPasswordHash();
        if (!passwordEncoder.matches(currentPassword, verifiedHash)) {
            throttle.recordFailure(throttleKey);
            throw new CurrentPasswordIncorrectException();
        }
        // The current password is verified, so plain equality is enough; no second BCrypt check.
        if (newPassword.equals(currentPassword)) {
            throw new PasswordUnchangedException();
        }
        String newHash = passwordEncoder.encode(newPassword);

        ChangeResult result = tx.execute(status -> {
            User managed = users.findForUpdateById(userId).orElseThrow();
            if (managed.getStatus() != UserStatus.ACTIVE) {
                return ChangeResult.of(ChangeStatus.INACTIVE);
            }
            if (!managed.getPasswordHash().equals(verifiedHash)) {
                // Changed or reset by another request since we checked: the password we verified is gone.
                return ChangeResult.of(ChangeStatus.STALE);
            }
            Instant now = clock.instant();
            int revoked = setPassword(managed, newHash, now);
            RefreshTokens.Issued refresh = refreshTokens.issue(userId, UUID.randomUUID(), userAgent);
            auditLog.record(new AuditEvent(null, userId, PASSWORD_CHANGED, AuthService.ENTITY_TYPE, userId,
                Map.of("revokedRefreshTokens", revoked), clientIp));
            return new ChangeResult(ChangeStatus.CHANGED, new AuthService.Session(accessTokens.issue(userId),
                accessTokens.ttlSeconds(), refresh.rawToken(), refreshTokens.ttl()));
        });

        return switch (result.status()) {
            case CHANGED -> {
                throttle.reset(throttleKey);
                yield result.session();
            }
            case INACTIVE -> throw new AccountInactiveException();
            case STALE -> throw new CurrentPasswordIncorrectException();
        };
    }

    // ----------------------------------------------------------------- reset

    /**
     * Sets a new password with a reset link (FR-075). Marks the link used and revokes every session
     * of the user; does not log the user in.
     *
     * <p>The row lock makes two simultaneous redemptions of one link run one after the other: the
     * second sees the link marked used.
     *
     * @throws ResetLinkInvalidException if the token is malformed, unknown, expired, used or revoked,
     *     or its user is not ACTIVE; the same exception in every case
     */
    public void redeemResetLink(String rawToken, String newPassword, InetAddress clientIp) {
        if (!RefreshTokens.isWellFormed(rawToken)) {
            throw new ResetLinkInvalidException();
        }
        String tokenHash = RefreshTokens.hash(rawToken);

        // Unlocked pre-check, so an unknown or dead link never costs a BCrypt hash. Rechecked under the lock.
        boolean plausible = resetLinks.findByTokenHash(tokenHash)
            .filter(link -> link.isRedeemableAt(clock.instant()))
            .isPresent();
        if (!plausible) {
            throw new ResetLinkInvalidException();
        }
        String newHash = passwordEncoder.encode(newPassword);

        Boolean redeemed = tx.execute(status -> {
            Optional<PasswordResetToken> row = resetLinks.findForUpdateByTokenHash(tokenHash);
            Instant now = clock.instant();
            if (row.isEmpty() || !row.get().isRedeemableAt(now)) {
                return false;
            }
            PasswordResetToken link = row.get();
            Optional<User> user = users.findForUpdateById(link.getUserId());
            if (user.isEmpty() || user.get().getStatus() != UserStatus.ACTIVE) {
                return false;
            }
            link.setUsedAt(now);
            int revoked = setPassword(user.get(), newHash, now);
            // Never the token or its hash: the link's row id is enough to match it to PASSWORD_RESET_ISSUED.
            auditLog.record(new AuditEvent(null, link.getUserId(), PASSWORD_RESET_COMPLETED, AuthService.ENTITY_TYPE,
                link.getUserId(), Map.of("resetLinkId", link.getId().toString(), "revokedRefreshTokens", revoked),
                clientIp));
            return true;
        });
        if (!Boolean.TRUE.equals(redeemed)) {
            throw new ResetLinkInvalidException();
        }
    }

    /**
     * Stores the new hash, clears {@code must_change_password} and revokes every refresh token of the
     * user. The revocation flushes pending changes and then clears the persistence context, so
     * {@code user} (and anything else loaded) is detached afterwards. Returns how many were revoked.
     */
    private int setPassword(User user, String newHash, Instant now) {
        user.setPasswordHash(newHash);
        user.setMustChangePassword(false);
        return refreshTokenRepository.revokeAllForUser(user.getId(), now);
    }

    /** The access token is valid but its user does not exist: same 401 as a bad token (as {@code /me}). */
    private static ServeflowException unauthenticated() {
        return new ServeflowException(HttpStatus.UNAUTHORIZED, ProblemDetailsAuthenticationEntryPoint.CODE,
            "Authentication is required.");
    }
}
