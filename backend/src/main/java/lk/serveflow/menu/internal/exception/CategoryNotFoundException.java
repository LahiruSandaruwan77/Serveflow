package lk.serveflow.menu.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 422 {@code CATEGORY_NOT_FOUND}: the {@code categoryId} in a request body is unknown, or a category of
 * another restaurant or tenant (BR-005); the cases are not distinguished. A category named in the URL
 * is {@code MENU_CATEGORY_NOT_FOUND} (404) instead.
 */
public class CategoryNotFoundException extends ServeflowException {

    public static final String CODE = "CATEGORY_NOT_FOUND";

    public CategoryNotFoundException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, "The category does not exist in this restaurant.");
    }
}