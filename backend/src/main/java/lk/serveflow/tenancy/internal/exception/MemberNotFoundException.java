package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 404 {@code MEMBER_NOT_FOUND} (FR-007, FR-018): the membership id is malformed, unknown or belongs to
 * another tenant; the cases are not distinguished.
 */
public class MemberNotFoundException extends ServeflowException {

    public static final String CODE = "MEMBER_NOT_FOUND";

    public MemberNotFoundException() {
        super(HttpStatus.NOT_FOUND, CODE, "The staff member was not found.");
    }
}