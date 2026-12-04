package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code INVITATION_EMAIL_MISMATCH} (FR-074): a logged-in user tried to accept an invitation
 * addressed to another email.
 */
public class InvitationEmailMismatchException extends ServeflowException {

    public static final String CODE = "INVITATION_EMAIL_MISMATCH";

    public InvitationEmailMismatchException() {
        super(HttpStatus.FORBIDDEN, CODE, "This invitation was sent to a different email address.");
    }
}
