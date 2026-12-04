package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code ACCOUNT_EXISTS_LOGIN_REQUIRED} (FR-074): an anonymous accept for an email that has an
 * account, including one created while the request ran. The client sends the person to log in and
 * accepts again with their access token. Nothing is changed.
 */
public class AccountExistsLoginRequiredException extends ServeflowException {

    public static final String CODE = "ACCOUNT_EXISTS_LOGIN_REQUIRED";

    public AccountExistsLoginRequiredException() {
        super(HttpStatus.CONFLICT, CODE, "An account with this email already exists. Log in to accept the invitation.");
    }
}
