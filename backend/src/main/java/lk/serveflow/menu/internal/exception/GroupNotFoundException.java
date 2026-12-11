package lk.serveflow.menu.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 404 {@code GROUP_NOT_FOUND}: the modifier group id in the path is malformed, unknown, or belongs to
 * another restaurant or tenant; the cases are not distinguished (FR-007, FR-076). A group id in a request
 * body is {@code MODIFIER_GROUP_NOT_FOUND} (422) instead.
 */
public class GroupNotFoundException extends ServeflowException {

    public static final String CODE = "GROUP_NOT_FOUND";

    public GroupNotFoundException() {
        super(HttpStatus.NOT_FOUND, CODE, "Modifier group not found.");
    }
}
