package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 409 {@code RESTAURANT_HAS_ACTIVE_BRANCHES} (FR-011, ADR-12): a restaurant cannot be set
 * {@code INACTIVE} while any of its branches is still {@code ACTIVE}. Deactivate the branches first.
 */
public class RestaurantHasActiveBranchesException extends ServeflowException {

    public static final String CODE = "RESTAURANT_HAS_ACTIVE_BRANCHES";

    public RestaurantHasActiveBranchesException() {
        super(HttpStatus.CONFLICT, CODE, "Deactivate the restaurant's branches before deactivating the restaurant.");
    }
}
