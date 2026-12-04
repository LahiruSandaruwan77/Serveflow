package lk.serveflow.shared.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;

/**
 * 400 {@code VALIDATION_FAILED} raised by code rather than by Bean Validation, e.g. for query
 * parameters or rules that depend on several fields. The response has the same {@code errors}
 * object (field or parameter name → message) as a Bean Validation failure (SRS 5.2).
 */
public class ValidationFailedException extends ServeflowException {

    public static final String CODE = "VALIDATION_FAILED";

    private final Map<String, String> errors;

    public ValidationFailedException(Map<String, String> errors) {
        super(HttpStatus.BAD_REQUEST, CODE, "One or more fields are invalid.");
        Objects.requireNonNull(errors, "errors");
        if (errors.isEmpty()) {
            throw new IllegalArgumentException("errors must not be empty");
        }
        this.errors = Collections.unmodifiableMap(new LinkedHashMap<>(errors));
    }

    public static ValidationFailedException of(String field, String message) {
        return new ValidationFailedException(Map.of(field, message));
    }

    /** Field or parameter name → message. */
    public Map<String, String> getErrors() {
        return errors;
    }
}
