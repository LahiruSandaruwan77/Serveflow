package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/** 403 {@code MEMBERSHIP_INACTIVE} (FR-008): the caller's membership in this tenant has been deactivated. */
public class MembershipInactiveException extends ServeflowException {

    public static final String CODE = "MEMBERSHIP_INACTIVE";

    public MembershipInactiveException() {
        super(HttpStatus.FORBIDDEN, CODE, "Your membership in this business has been deactivated.");
    }
}
