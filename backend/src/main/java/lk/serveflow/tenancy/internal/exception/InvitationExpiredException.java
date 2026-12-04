package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 410 {@code INVITATION_EXPIRED} (BR-036): the invitation was PENDING but its 72 hours have passed.
 */
public class InvitationExpiredException extends ServeflowException {

    public static final String CODE = "INVITATION_EXPIRED";

    public InvitationExpiredException() {
        super(HttpStatus.GONE, CODE, "This invitation has expired. Ask for a new one.");
    }
}
