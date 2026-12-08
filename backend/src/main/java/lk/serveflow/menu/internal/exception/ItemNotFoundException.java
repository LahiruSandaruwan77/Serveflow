package lk.serveflow.menu.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 404 {@code ITEM_NOT_FOUND}: the item id in the path is malformed, unknown, or belongs to another
 * restaurant or tenant; the cases are not distinguished (FR-007, FR-023).
 */
public class ItemNotFoundException extends ServeflowException {

    public static final String CODE = "ITEM_NOT_FOUND";

    public ItemNotFoundException() {
        super(HttpStatus.NOT_FOUND, CODE, "Menu item not found.");
    }
}