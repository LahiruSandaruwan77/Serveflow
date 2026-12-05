package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code MEMBER_NOT_ACTIVE} (FR-075): a reset link was requested for a member whose membership or
 * user account is not ACTIVE.
 */
public class MemberNotActiveException extends ServeflowException {

    public static final String CODE = "MEMBER_NOT_ACTIVE";

    public MemberNotActiveException() {
        super(HttpStatus.CONFLICT, CODE, "Reset links can only be issued for active staff members.");
    }
}