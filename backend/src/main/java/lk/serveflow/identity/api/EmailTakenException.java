package lk.serveflow.identity.api;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code EMAIL_TAKEN}. Revealing that an email is registered is accepted for owner sign-up
 * (issue #14); login must not reveal it.
 */
public class EmailTakenException extends ServeflowException {

    public static final String CODE = "EMAIL_TAKEN";

    public EmailTakenException() {
        super(HttpStatus.CONFLICT, CODE, "An account with this email already exists.");
    }
}
