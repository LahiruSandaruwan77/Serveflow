package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code BRANCH_CODE_TAKEN} (FR-013): another branch of this tenant already uses the code,
 * compared after trimming and upper-casing.
 */
public class BranchCodeTakenException extends ServeflowException {

    public static final String CODE = "BRANCH_CODE_TAKEN";

    public BranchCodeTakenException() {
        super(HttpStatus.CONFLICT, CODE, "Another branch already uses this code.");
    }
}
