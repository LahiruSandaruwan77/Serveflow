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
import lk.serveflow.identity.internal.exception.InvalidCredentialsException;
import lk.serveflow.identity.internal.exception.InvalidRefreshTokenException;
import lk.serveflow.identity.internal.exception.TooManyAttemptsException;
import lk.serveflow.identity.internal.model.RefreshToken;
import lk.serveflow.identity.internal.model.User;
import lk.serveflow.identity.internal.model.UserStatus;
import lk.serveflow.identity.internal.repository.RefreshTokenRepository;
import lk.serveflow.identity.internal.repository.UserRepository;
import lk.serveflow.shared.Emails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Login, refresh-token rotation and logout (FR-001, FR-002, FR-003, FR-008, FR-069, ADR-03).
 *
 * <p><b>Failures must commit.</b> A failed login still writes {@code LOGIN_FAILED}, and a reused
 * refresh token still revokes its family. Throwing out of a {@code @Transactional} method would roll
 * those writes back, so each step runs in a {@link TransactionTemplate} that returns an outcome,
 * and the error is thrown only after the commit.
 *
 * <p>BCrypt runs outside any transaction, so a slow hash never holds a database connection.
 */
@Service
public class AuthService {

    public static final String LOGIN_SUCCEEDED = "LOGIN_SUCCEEDED";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";
    public static final String REFRESH_TOKEN_REUSE_DETECTED = "REFRESH_TOKEN_REUSE_DETECTED";
    static final String ENTITY_TYPE = "USER";

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** Why a login failed. Stored in the audit entry only; the client never sees it. */
    enum FailureReason { UNKNOWN_EMAIL, WRONG_PASSWORD, ACCOUNT_INACTIVE }

    /**
     * Tokens for a logged-in session. {@code toString} never prints them.
     *
     * @param accessTokenTtlSeconds the response's {@code expiresIn}
     * @param refreshTokenTtl       the cookie's {@code Max-Age}
     */
    public record Session(String accessToken, long accessTokenTtlSeconds, String refreshToken, Duration refreshTokenTtl) {
        @Override
        public String toString() {
            return "Session[accessToken=[REDACTED], refreshToken=[REDACTED]]";
        }
    }

    private enum RefreshStatus { ROTATED, INVALID, REUSED, INACTIVE }

    private record RefreshResult(RefreshStatus status, Session session) {
        static RefreshResult of(RefreshStatus status) {
            return new RefreshResult(status, null);
        }
    }

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokens refreshTokens;
    private final AccessTokenIssuer accessTokens;
    private final LoginThrottle throttle;
    private final PasswordEncoder passwordEncoder;
    private final AuditLog auditLog;
    private final TransactionTemplate tx;
    private final Clock clock;
    /** Checked for unknown emails so they take as long as a wrong password (no user enumeration). */
    private final String dummyPasswordHash;

    AuthService(UserRepository users, RefreshTokenRepository refreshTokenRepository, RefreshTokens refreshTokens,
                AccessTokenIssuer accessTokens, LoginThrottle throttle, PasswordEncoder passwordEncoder,
                AuditLog auditLog, PlatformTransactionManager transactionManager, Clock clock) {
        this.users = users;
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokens = refreshTokens;
        this.accessTokens = accessTokens;
        this.throttle = throttle;
        this.passwordEncoder = passwordEncoder;
        this.auditLog = auditLog;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // ------------------------------------------------------------------ login

    /**
     * @throws TooManyAttemptsException    while the email is locked, before the password is checked
     * @throws InvalidCredentialsException for an unknown email or a wrong password
     * @throws AccountInactiveException    for the correct password of an INACTIVE user
     */
    public Session login(String email, String rawPassword, InetAddress clientIp, String userAgent) {
        String normalizedEmail = Emails.normalize(email);

        Optional<Duration> locked = throttle.lockedFor(normalizedEmail);
        if (locked.isPresent()) {
            throw new TooManyAttemptsException(locked.get());
        }

        Optional<User> found = users.findByEmail(normalizedEmail);
        // Always run BCrypt, against a dummy hash when the email is unknown, so timing is similar.
        boolean passwordMatches = passwordEncoder.matches(rawPassword,
            found.map(User::getPasswordHash).orElse(dummyPasswordHash));

        if (found.isEmpty() || !passwordMatches) {
            FailureReason reason = found.isEmpty() ? FailureReason.UNKNOWN_EMAIL : FailureReason.WRONG_PASSWORD;
            UUID actor = found.map(User::getId).orElse(null);
            tx.executeWithoutResult(status -> auditLoginFailed(normalizedEmail, actor, reason, clientIp));
            throttle.recordFailure(normalizedEmail);
            throw new InvalidCredentialsException();
        }

        User user = found.get();
        if (user.getStatus() != UserStatus.ACTIVE) {
            // The password was right, so this is not a guessing attempt: not counted by the throttle.
            tx.executeWithoutResult(status ->
                auditLoginFailed(normalizedEmail, user.getId(), FailureReason.ACCOUNT_INACTIVE, clientIp));
            throw new AccountInactiveException();
        }

        throttle.reset(normalizedEmail);
        return tx.execute(status -> {
            User managed = users.findById(user.getId()).orElseThrow();
            managed.setLastLoginAt(clock.instant());
            RefreshTokens.Issued refresh = refreshTokens.issue(managed.getId(), UUID.randomUUID(), userAgent);
            auditLog.record(new AuditEvent(null, managed.getId(), LOGIN_SUCCEEDED, ENTITY_TYPE, managed.getId(),
                Map.of("email", normalizedEmail), clientIp));
            return newSession(managed.getId(), refresh);
        });
    }

    private void auditLoginFailed(String normalizedEmail, UUID actorUserId, FailureReason reason, InetAddress clientIp) {
        // Never the password. The email is the normalised address the client sent.
        auditLog.record(new AuditEvent(null, actorUserId, LOGIN_FAILED, ENTITY_TYPE, actorUserId,
            Map.of("email", normalizedEmail, "reason", reason.name()), clientIp));
    }

    // ---------------------------------------------------------------- refresh

    /**
     * Rotates the refresh token: revokes the presented one and issues a new one in the same family.
     *
     * <p>Presenting a token that was already revoked means it was copied (or two requests raced with
     * it), so every token in its family is revoked, including any newer one, and the user must log
     * in again (FR-069). The row lock makes two concurrent refreshes with the same token run one after
     * the other: the second sees a revoked token and revokes the family. Reuse is audited as
     * {@value #REFRESH_TOKEN_REUSE_DETECTED} in the same transaction as the revocation (FR-068).
     *
     * @throws InvalidRefreshTokenException if the token is missing, unknown, expired or reused
     * @throws AccountInactiveException     if the user has been deactivated; the family is revoked
     */
    public Session refresh(String rawToken, InetAddress clientIp, String userAgent) {
        if (!RefreshTokens.isWellFormed(rawToken)) {
            throw new InvalidRefreshTokenException();
        }
        String tokenHash = RefreshTokens.hash(rawToken);

        RefreshResult result = tx.execute(status -> {
            Optional<RefreshToken> row = refreshTokenRepository.findForUpdateByTokenHash(tokenHash);
            if (row.isEmpty()) {
                return RefreshResult.of(RefreshStatus.INVALID);
            }
            RefreshToken token = row.get();
            Instant now = clock.instant();
            if (token.getRevokedAt() != null) {
                int revoked = refreshTokenRepository.revokeFamily(token.getFamilyId(), now);
                // Never the token or its hash: the family id is enough to investigate.
                auditLog.record(new AuditEvent(null, token.getUserId(), REFRESH_TOKEN_REUSE_DETECTED, ENTITY_TYPE,
                    token.getUserId(), Map.of("familyId", token.getFamilyId().toString()), clientIp));
                log.warn("Revoked refresh token reused: revoked token family {} of user {} ({} active tokens revoked)",
                    token.getFamilyId(), token.getUserId(), revoked);
                return RefreshResult.of(RefreshStatus.REUSED);
            }
            if (!token.getExpiresAt().isAfter(now)) {
                return RefreshResult.of(RefreshStatus.INVALID);
            }
            Optional<User> user = users.findById(token.getUserId());
            if (user.isEmpty() || user.get().getStatus() != UserStatus.ACTIVE) {
                refreshTokenRepository.revokeFamily(token.getFamilyId(), now);
                return RefreshResult.of(user.isEmpty() ? RefreshStatus.INVALID : RefreshStatus.INACTIVE);
            }
            token.setRevokedAt(now);
            RefreshTokens.Issued next = refreshTokens.issue(token.getUserId(), token.getFamilyId(), userAgent);
            return new RefreshResult(RefreshStatus.ROTATED, newSession(token.getUserId(), next));
        });

        return switch (result.status()) {
            case ROTATED -> result.session();
            case INACTIVE -> throw new AccountInactiveException();
            case INVALID, REUSED -> throw new InvalidRefreshTokenException();
        };
    }

    // ----------------------------------------------------------------- logout

    /** Revokes the token's whole family if the token is known. Idempotent; never fails (FR-002). */
    public void logout(String rawToken) {
        if (!RefreshTokens.isWellFormed(rawToken)) {
            return;
        }
        String tokenHash = RefreshTokens.hash(rawToken);
        tx.executeWithoutResult(status -> refreshTokenRepository.findByTokenHash(tokenHash)
            .ifPresent(token -> refreshTokenRepository.revokeFamily(token.getFamilyId(), clock.instant())));
    }

    private Session newSession(UUID userId, RefreshTokens.Issued refresh) {
        return new Session(accessTokens.issue(userId), accessTokens.ttlSeconds(), refresh.rawToken(), refreshTokens.ttl());
    }
}
