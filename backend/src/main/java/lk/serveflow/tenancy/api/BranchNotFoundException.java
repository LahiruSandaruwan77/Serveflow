package lk.serveflow.tenancy.api;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 404 {@code BRANCH_NOT_FOUND}: the branch does not exist or belongs to another tenant. The two
 * cases return the same body so other tenants' branches are never revealed (FR-007).
 */
public class BranchNotFoundException extends ServeflowException {

    public static final String CODE = "BRANCH_NOT_FOUND";

    public BranchNotFoundException() {
        super(HttpStatus.NOT_FOUND, CODE, "Branch not found.");
    }
}
