package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code MEMBER_OUT_OF_SCOPE} (SRS 2.5, BR-004): a MANAGER acting on a member they may not manage:
 * an OWNER or MANAGER, or a member with branches (or all branches) outside the manager's own.
 */
public class MemberOutOfScopeException extends ServeflowException {

    public static final String CODE = "MEMBER_OUT_OF_SCOPE";

    public MemberOutOfScopeException() {
        super(HttpStatus.FORBIDDEN, CODE, "This staff member is outside your permissions.");
    }
}