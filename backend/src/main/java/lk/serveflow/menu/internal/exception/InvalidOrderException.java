package lk.serveflow.menu.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 422 {@code INVALID_ORDER}: the {@code orderedIds} of a reorder is not exactly the ids it must list,
 * inactive ones included, each once: an id is missing, extra, unknown, another restaurant's (or group's),
 * or repeated. Used by the category reorder (FR-021) and the option reorder of a modifier group (FR-077).
 */
public class InvalidOrderException extends ServeflowException {

    public static final String CODE = "INVALID_ORDER";

    public InvalidOrderException() {
        this("orderedIds must list every category of the restaurant exactly once.");
    }

    public InvalidOrderException(String detail) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, detail);
    }
}
