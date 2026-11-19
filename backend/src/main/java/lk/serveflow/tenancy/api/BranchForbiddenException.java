package lk.serveflow.tenancy.api;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code BRANCH_FORBIDDEN} (BR-004, FR-006): the branch belongs to the caller's tenant, but
 * their membership is restricted to other branches.
 */
public class BranchForbiddenException extends ServeflowException {

    public static final String CODE = "BRANCH_FORBIDDEN";

    public BranchForbiddenException() {
        super(HttpStatus.FORBIDDEN, CODE, "You are not assigned to this branch.");
    }
}
