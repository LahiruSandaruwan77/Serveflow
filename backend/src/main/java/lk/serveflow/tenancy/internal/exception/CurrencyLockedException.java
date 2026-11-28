package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code CURRENCY_LOCKED} (FR-072): the tenant already has orders, so its currency can no longer
 * change. Sending the current currency again is not a change and never fails.
 */
public class CurrencyLockedException extends ServeflowException {

    public static final String CODE = "CURRENCY_LOCKED";

    public CurrencyLockedException() {
        super(HttpStatus.CONFLICT, CODE, "The currency cannot change once the tenant has orders.");
    }
}
