package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code USER_ACCOUNT_INACTIVE} (FR-008, FR-018): activating a membership whose user account is not
 * ACTIVE. The account is managed by the platform, not by the tenant.
 */
public class UserAccountInactiveException extends ServeflowException {

    public static final String CODE = "USER_ACCOUNT_INACTIVE";

    public UserAccountInactiveException() {
        super(HttpStatus.CONFLICT, CODE, "The person's user account is inactive, so the membership cannot be activated.");
    }
}