package lk.serveflow.identity.api;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code ACCOUNT_INACTIVE} (FR-008): the user's account is deactivated. Only returned after the
 * caller has proven who they are (correct password, valid refresh token or access token), so it
 * does not reveal anything to someone guessing emails.
 */
public class AccountInactiveException extends ServeflowException {

    public static final String CODE = "ACCOUNT_INACTIVE";

    public AccountInactiveException() {
        super(HttpStatus.FORBIDDEN, CODE, "This account has been deactivated.");
    }
}
