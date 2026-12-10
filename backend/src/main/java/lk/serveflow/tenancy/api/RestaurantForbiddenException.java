package lk.serveflow.tenancy.api;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 403 {@code RESTAURANT_FORBIDDEN} (BR-004, FR-006, decision D3): the restaurant belongs to the caller's
 * tenant, but their membership is restricted to branches of other restaurants.
 */
public class RestaurantForbiddenException extends ServeflowException {

    public static final String CODE = "RESTAURANT_FORBIDDEN";

    public RestaurantForbiddenException() {
        super(HttpStatus.FORBIDDEN, CODE, "You are not assigned to any branch of this restaurant.");
    }
}
