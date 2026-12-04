package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 422 {@code BRANCH_ASSIGNMENT_REQUIRED} (FR-017, BR-004): the change would leave a non-OWNER member
 * with neither all branches nor at least one branch, e.g. demoting an OWNER, or turning
 * {@code allBranches} off, without naming branches in the same request.
 */
public class BranchAssignmentRequiredException extends ServeflowException {

    public static final String CODE = "BRANCH_ASSIGNMENT_REQUIRED";

    public BranchAssignmentRequiredException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, "Give the member all branches or at least one branch.");
    }
}