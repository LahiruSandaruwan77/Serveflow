package lk.serveflow.menu.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 422 {@code GROUP_MIN_EXCEEDS_OPTIONS} (FR-076, FR-077): the change would leave a modifier group with
 * fewer active options than its {@code minSelections}, so no customer could order an item that uses it.
 * Raised by creating such a group, raising {@code minSelections}, or deactivating an option. Nothing is
 * changed.
 */
public class GroupMinExceedsOptionsException extends ServeflowException {

    public static final String CODE = "GROUP_MIN_EXCEEDS_OPTIONS";

    public GroupMinExceedsOptionsException(int minSelections, long activeOptions) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, "The group needs at least " + minSelections
            + " active option(s) but would have " + activeOptions + ".");
    }
}
