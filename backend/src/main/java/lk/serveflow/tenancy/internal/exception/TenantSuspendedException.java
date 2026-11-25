package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code TENANT_SUSPENDED} (BR-031, FR-008): the tenant is suspended, so its members cannot
 * perform tenant operations.
 */
public class TenantSuspendedException extends ServeflowException {

    public static final String CODE = "TENANT_SUSPENDED";

    public TenantSuspendedException() {
        super(HttpStatus.FORBIDDEN, CODE, "This business account is suspended.");
    }
}
