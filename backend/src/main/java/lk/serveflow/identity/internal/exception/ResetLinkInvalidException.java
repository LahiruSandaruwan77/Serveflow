package lk.serveflow.identity.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 410 {@code RESET_LINK_INVALID} (FR-075): the password-reset link is malformed, unknown, expired,
 * already used, revoked by a newer link, or its user is no longer active. One detail for every case,
 * so the response does not reveal which.
 */
public class ResetLinkInvalidException extends ServeflowException {

    public static final String CODE = "RESET_LINK_INVALID";

    public ResetLinkInvalidException() {
        super(HttpStatus.GONE, CODE, "This password-reset link is invalid or has expired. Ask for a new one.");
    }
}
