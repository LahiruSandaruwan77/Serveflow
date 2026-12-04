package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 404 {@code INVITATION_NOT_FOUND}: an unknown or malformed invitation token, or an invitation id that
 * does not exist or belongs to another tenant. The cases are not distinguished (FR-007).
 */
public class InvitationNotFoundException extends ServeflowException {

    public static final String CODE = "INVITATION_NOT_FOUND";

    public InvitationNotFoundException() {
        super(HttpStatus.NOT_FOUND, CODE, "Invitation not found.");
    }
}
