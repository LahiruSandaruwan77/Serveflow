package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code BRANCH_HAS_OPEN_ORDERS} (FR-012, ADR-12): a branch cannot be set {@code INACTIVE} while it
 * has orders that are not yet completed or cancelled.
 */
public class BranchHasOpenOrdersException extends ServeflowException {

    public static final String CODE = "BRANCH_HAS_OPEN_ORDERS";

    public BranchHasOpenOrdersException() {
        super(HttpStatus.CONFLICT, CODE, "Complete or cancel the branch's open orders before deactivating it.");
    }
}
