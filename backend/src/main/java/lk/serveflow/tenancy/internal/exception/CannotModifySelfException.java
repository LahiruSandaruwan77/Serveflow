package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code CANNOT_MODIFY_SELF} (FR-018, FR-075): changing one's own membership or issuing a reset link
 * for oneself. Users change their own password with {@code POST /me/password}.
 */
public class CannotModifySelfException extends ServeflowException {

    public static final String CODE = "CANNOT_MODIFY_SELF";

    public CannotModifySelfException() {
        super(HttpStatus.FORBIDDEN, CODE, "You cannot change your own membership or reset your own password here.");
    }
}