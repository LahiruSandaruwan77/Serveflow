package lk.serveflow.tenancy.internal.exception;

import java.util.Collection;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code BRANCH_FIELD_FORBIDDEN} (FR-073, SRS 2.5): a MANAGER sent a branch field only an OWNER
 * may change. A MANAGER may change only the operational settings (service charge, tax, QR ordering).
 * Nothing in the request is applied.
 */
public class BranchFieldForbiddenException extends ServeflowException {

    public static final String CODE = "BRANCH_FIELD_FORBIDDEN";

    /** @param fields the request's OWNER-only field names; named in the message */
    public BranchFieldForbiddenException(Collection<String> fields) {
        super(HttpStatus.FORBIDDEN, CODE,
            "Your role may change only the branch's operational settings, not: " + String.join(", ", fields) + ".");
    }
}
