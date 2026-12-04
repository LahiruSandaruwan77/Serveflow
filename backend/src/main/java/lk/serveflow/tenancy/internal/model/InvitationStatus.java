package lk.serveflow.tenancy.internal.model;

/**
 * Stored status of a staff invitation. Matches {@code ck_user_invitations_status} (BR-036).
 *
 * <p>A {@code PENDING} row past its expiry counts as {@code EXPIRED} everywhere; use
 * {@link UserInvitation#effectiveStatus} rather than the stored value.
 */
public enum InvitationStatus {
    PENDING,
    ACCEPTED,
    REVOKED,
    EXPIRED
}
