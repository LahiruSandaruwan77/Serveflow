package lk.serveflow.identity.api;

import java.net.InetAddress;
import java.util.UUID;

/**
 * Issues password-reset links (FR-075). The caller decides who may issue a link for whom (an OWNER
 * or MANAGER for staff they may manage, SRS 2.5); this service does not check permissions.
 *
 * <p>Runs in the caller's transaction (it writes an audit entry, which needs one), or starts its own.
 */
public interface PasswordResetService {

    /**
     * Issues a single-use reset link for an ACTIVE user; revokes the user's earlier unused links.
     * Writes the {@code PASSWORD_RESET_ISSUED} audit entry in {@code tenantId}.
     *
     * @param tenantId       the tenant the issuer acts in; recorded in the audit entry
     * @param issuedByUserId the OWNER or MANAGER issuing the link
     * @param targetUserId   the user whose password will be reset
     * @param clientIp       the issuer's address for the audit entry; may be {@code null}
     * @throws AccountInactiveException if the target user is not ACTIVE
     * @throws IllegalArgumentException if no user has {@code targetUserId}
     */
    IssuedResetLink issue(UUID tenantId, UUID issuedByUserId, UUID targetUserId, InetAddress clientIp);
}
