package lk.serveflow.menu.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 404 {@code OPTION_NOT_FOUND}: the option id in the path is malformed, unknown, or not an option of the
 * group in the path (another group's, restaurant's or tenant's); the cases are not distinguished (FR-077).
 */
public class OptionNotFoundException extends ServeflowException {

    public static final String CODE = "OPTION_NOT_FOUND";

    public OptionNotFoundException() {
        super(HttpStatus.NOT_FOUND, CODE, "Modifier option not found in this group.");
    }
}
