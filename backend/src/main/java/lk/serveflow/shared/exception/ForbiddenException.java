package lk.serveflow.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * 403 {@code FORBIDDEN} (FR-004, FR-007): the caller is a member of the tenant but their role may
 * not perform this operation (SRS 2.5).
 */
public class ForbiddenException extends ServeflowException {

    public static final String CODE = "FORBIDDEN";

    public ForbiddenException() {
        super(HttpStatus.FORBIDDEN, CODE, "Your role does not allow this operation.");
    }
}
