package lk.serveflow.identity.api;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code PASSWORD_CHANGE_REQUIRED} (FR-071, decision D6): the user is flagged
 * {@code must_change_password} and must call {@code POST /api/v1/me/password} before using any
 * tenant-scoped endpoint. Login, refresh, logout and {@code /me} keep working.
 */
public class PasswordChangeRequiredException extends ServeflowException {

    public static final String CODE = "PASSWORD_CHANGE_REQUIRED";

    public PasswordChangeRequiredException() {
        super(HttpStatus.FORBIDDEN, CODE, "You must change your password before continuing.");
    }
}
