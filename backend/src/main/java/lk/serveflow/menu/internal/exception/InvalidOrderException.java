package lk.serveflow.menu.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 422 {@code INVALID_ORDER} (FR-021): {@code orderedIds} of a category reorder is not exactly the
 * restaurant's category ids, inactive ones included, each once: an id is missing, extra, unknown,
 * another restaurant's, or repeated.
 */
public class InvalidOrderException extends ServeflowException {

    public static final String CODE = "INVALID_ORDER";

    public InvalidOrderException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, "orderedIds must list every category of the restaurant exactly once.");
    }
}