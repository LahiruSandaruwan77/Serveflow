package lk.serveflow.menu.internal.exception;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpStatus;

/**
 * 422 {@code INVALID_IMAGE_URL} (FR-022, ADR-11): an item's {@code imageUrl} is not acceptable. Until
 * image upload exists (issue 9), only {@code null} is accepted.
 */
public class InvalidImageUrlException extends ServeflowException {

    public static final String CODE = "INVALID_IMAGE_URL";

    public InvalidImageUrlException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, CODE, "Image URLs cannot be set yet; send null.");
    }
}