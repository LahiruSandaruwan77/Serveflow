package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code INVITATION_OUT_OF_SCOPE} (SRS 2.5, BR-004): a MANAGER tried to resend or revoke an
 * invitation they could not have issued (another role, or branches outside their own).
 */
public class InvitationOutOfScopeException extends ServeflowException {

    public static final String CODE = "INVITATION_OUT_OF_SCOPE";

    public InvitationOutOfScopeException() {
        super(HttpStatus.FORBIDDEN, CODE, "This invitation is outside your permissions.");
    }
}
