package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 422 {@code BRANCH_NO_LONGER_ACTIVE} (BR-036): a branch listed in the invitation was deactivated
 * between issue and accept. Nothing is changed; the invitation stays pending.
 */
public class BranchNoLongerActiveException extends ServeflowException {

    public static final String CODE = "BRANCH_NO_LONGER_ACTIVE";

    public BranchNoLongerActiveException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, "A branch of this invitation is no longer active. Ask for a new invitation.");
    }
}
