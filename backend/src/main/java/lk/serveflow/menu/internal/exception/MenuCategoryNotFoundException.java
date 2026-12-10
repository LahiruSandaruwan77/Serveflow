package lk.serveflow.menu.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 404 {@code MENU_CATEGORY_NOT_FOUND}: the category id in the path is malformed, unknown, or belongs to
 * another restaurant or tenant; the cases are not distinguished (FR-007, FR-021).
 */
public class MenuCategoryNotFoundException extends ServeflowException {

    public static final String CODE = "MENU_CATEGORY_NOT_FOUND";

    public MenuCategoryNotFoundException() {
        super(HttpStatus.NOT_FOUND, CODE, "Menu category not found.");
    }
}