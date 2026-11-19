package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 404 {@code TENANT_NOT_FOUND}: the tenant id is malformed, does not exist, or the caller has no
 * membership in it. All cases return the same body, so a tenant's existence is never revealed
 * (FR-005, FR-007). A SUPER_ADMIN without a membership gets this too (SRS 2.4.1).
 */
public class TenantNotFoundException extends ServeflowException {

    public static final String CODE = "TENANT_NOT_FOUND";

    public TenantNotFoundException() {
        super(HttpStatus.NOT_FOUND, CODE, "Tenant not found.");
    }
}
