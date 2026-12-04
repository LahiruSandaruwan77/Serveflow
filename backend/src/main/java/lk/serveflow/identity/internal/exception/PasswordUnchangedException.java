package lk.serveflow.identity.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/** 422 {@code PASSWORD_UNCHANGED}: the new password is the same as the current one (FR-071). */
public class PasswordUnchangedException extends ServeflowException {

    public static final String CODE = "PASSWORD_UNCHANGED";

    public PasswordUnchangedException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, "The new password must be different from the current one.");
    }
}
