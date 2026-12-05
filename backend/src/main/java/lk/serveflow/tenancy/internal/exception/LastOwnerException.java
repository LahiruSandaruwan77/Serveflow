package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code LAST_OWNER} (FR-018, FR-019): the change would leave the tenant without an ACTIVE OWNER.
 * Nothing is changed.
 */
public class LastOwnerException extends ServeflowException {

    public static final String CODE = "LAST_OWNER";

    public LastOwnerException() {
        super(HttpStatus.CONFLICT, CODE, "The business must keep at least one active owner.");
    }
}