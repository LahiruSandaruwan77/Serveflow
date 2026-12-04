package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code INVITATION_NOT_PENDING} (BR-036): resend or revoke of an invitation that is accepted,
 * revoked or expired (including a PENDING row past its expiry, for revoke).
 */
public class InvitationNotPendingException extends ServeflowException {

    public static final String CODE = "INVITATION_NOT_PENDING";

    public InvitationNotPendingException() {
        super(HttpStatus.CONFLICT, CODE, "Only a pending invitation can be resent or revoked.");
    }
}
