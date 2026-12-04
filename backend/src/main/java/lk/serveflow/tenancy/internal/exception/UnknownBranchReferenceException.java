package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 422 {@code BRANCH_NOT_FOUND}: a branch id in a request <em>body</em> (e.g. an invitation's
 * {@code branchIds}) is unknown, inactive or another tenant's; the cases are not distinguished.
 *
 * <p>Unlike {@link lk.serveflow.tenancy.api.BranchNotFoundException} (404), which is for a branch
 * named in the URL: here the resource addressed exists, but the body refers to something invalid.
 */
public class UnknownBranchReferenceException extends ServeflowException {

    public static final String CODE = "BRANCH_NOT_FOUND";

    public UnknownBranchReferenceException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, "One or more branches do not exist or are inactive.");
    }
}
