package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code INVITATION_PENDING} (BR-036): the tenant already has a usable invitation for this email.
 * Also returned when a concurrent request created one first ({@code uq_user_invitations_pending}).
 */
public class InvitationPendingException extends ServeflowException {

    public static final String CODE = "INVITATION_PENDING";

    public InvitationPendingException() {
        super(HttpStatus.CONFLICT, CODE, "An invitation for this email is already pending. Resend it instead.");
    }
}
