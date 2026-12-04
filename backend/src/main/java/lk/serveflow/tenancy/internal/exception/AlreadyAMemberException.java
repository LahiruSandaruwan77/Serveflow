package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code ALREADY_A_MEMBER} (BR-036): the email already has an ACTIVE membership in the tenant.
 * An INACTIVE membership does not count (decision D9: accepting reactivates it).
 */
public class AlreadyAMemberException extends ServeflowException {

    public static final String CODE = "ALREADY_A_MEMBER";

    public AlreadyAMemberException() {
        super(HttpStatus.CONFLICT, CODE, "This person is already an active member of the business.");
    }
}
