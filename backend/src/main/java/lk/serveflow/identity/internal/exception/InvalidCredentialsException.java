package lk.serveflow.identity.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 401 {@code INVALID_CREDENTIALS}. Used for both an unknown email and a wrong password, with the same
 * detail, so the response does not reveal which accounts exist.
 */
public class InvalidCredentialsException extends ServeflowException {

    public static final String CODE = "INVALID_CREDENTIALS";

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, CODE, "The email or password is incorrect.");
    }
}
