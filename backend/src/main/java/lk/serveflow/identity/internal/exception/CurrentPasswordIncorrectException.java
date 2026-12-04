package lk.serveflow.identity.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 422 {@code CURRENT_PASSWORD_INCORRECT}: a password change ({@code POST /api/v1/me/password}) sent
 * the wrong current password (FR-071). Not 401: the caller is authenticated, and a 401 would make
 * clients refresh their token and retry.
 */
public class CurrentPasswordIncorrectException extends ServeflowException {

    public static final String CODE = "CURRENT_PASSWORD_INCORRECT";

    public CurrentPasswordIncorrectException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, "The current password is incorrect.");
    }
}
