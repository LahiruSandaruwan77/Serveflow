package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code ROLE_NOT_ALLOWED} (SRS 2.5): a MANAGER tried to invite or assign a role other than
 * CASHIER or KITCHEN_STAFF.
 */
public class RoleNotAllowedException extends ServeflowException {

    public static final String CODE = "ROLE_NOT_ALLOWED";

    public RoleNotAllowedException() {
        super(HttpStatus.FORBIDDEN, CODE, "You may not invite or assign this role.");
    }
}
