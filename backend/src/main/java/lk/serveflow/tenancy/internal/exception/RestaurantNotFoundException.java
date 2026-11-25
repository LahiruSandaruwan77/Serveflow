package lk.serveflow.tenancy.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 404 {@code RESTAURANT_NOT_FOUND}: the restaurant does not exist or belongs to another tenant. The
 * two cases are not distinguished (FR-007).
 */
public class RestaurantNotFoundException extends ServeflowException {

    public static final String CODE = "RESTAURANT_NOT_FOUND";

    public RestaurantNotFoundException() {
        super(HttpStatus.NOT_FOUND, CODE, "Restaurant not found.");
    }
}
