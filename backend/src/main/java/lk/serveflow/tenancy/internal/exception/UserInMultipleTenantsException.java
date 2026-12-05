package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code USER_IN_MULTIPLE_TENANTS} (FR-019, FR-075): the member's user account also belongs to another
 * tenant, so a reset issued here could take over their access there. Nothing is issued.
 */
public class UserInMultipleTenantsException extends ServeflowException {

    public static final String CODE = "USER_IN_MULTIPLE_TENANTS";

    public UserInMultipleTenantsException() {
        super(HttpStatus.CONFLICT, CODE, "This person also belongs to another business, so their password cannot be reset here.");
    }
}