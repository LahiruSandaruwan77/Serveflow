package lk.serveflow.identity.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 401 {@code INVALID_REFRESH_TOKEN}: the refresh cookie is missing, unknown, expired or was already
 * used. The client must log in again. One detail for every case.
 */
public class InvalidRefreshTokenException extends ServeflowException {

    public static final String CODE = "INVALID_REFRESH_TOKEN";

    public InvalidRefreshTokenException() {
        super(HttpStatus.UNAUTHORIZED, CODE, "The session has expired. Log in again.");
    }
}
