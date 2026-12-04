package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 410 {@code INVITATION_NOT_ACTIVE} (BR-036): the invitation is accepted, revoked or expired by
 * status.
 */
public class InvitationNotActiveException extends ServeflowException {

    public static final String CODE = "INVITATION_NOT_ACTIVE";

    public InvitationNotActiveException() {
        super(HttpStatus.GONE, CODE, "This invitation has already been used or was revoked.");
    }
}
