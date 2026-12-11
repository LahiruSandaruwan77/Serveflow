package lk.serveflow.menu.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 422 {@code MODIFIER_GROUP_NOT_FOUND}: a group id in a request <b>body</b> (an item's {@code groupIds})
 * is unknown, or a group of another restaurant or tenant (BR-005); the cases are not distinguished. A
 * group named in the URL is {@code GROUP_NOT_FOUND} (404) instead.
 */
public class ModifierGroupNotFoundException extends ServeflowException {

    public static final String CODE = "MODIFIER_GROUP_NOT_FOUND";

    public ModifierGroupNotFoundException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, "A modifier group does not exist in this restaurant.");
    }
}
