package lk.serveflow.shared.web;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import lk.serveflow.shared.exception.ServeflowException;
import lk.serveflow.shared.exception.ValidationFailedException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;

/**
 * Returns RFC 9457 problem details for every error (ADR-13), each with a stable {@code code}.
 * Unexpected errors get a generic message plus a correlation id; details stay in the logs (NFR-013).
 *
 * <ul>
 *   <li>{@link ServeflowException} → its status, code and headers (e.g. {@code Retry-After}).</li>
 *   <li>Bean Validation failures, unknown JSON fields and wrong JSON types → 400
 *       {@code VALIDATION_FAILED} with {@code errors}: field path → message
 *       (e.g. {@code "owner.email"}).</li>
 *   <li>Unparseable JSON or a missing body → 400 {@code MALFORMED_REQUEST}.</li>
 *   <li>Other framework errors (405, 415, …) → the HTTP status name, e.g. {@code METHOD_NOT_ALLOWED}.</li>
 * </ul>
 *
 * <p>{@code instance} is the request path, except that a token in a path listed in
 * {@link #SECRET_PATH_PREFIXES} (password-reset and invitation links) is replaced with
 * {@value #REDACTED_SEGMENT}.
 *
 * <p>{@link ValidationFailedException} (raised by code, e.g. for query parameters) gets the same
 * {@code VALIDATION_FAILED} body with {@code errors} as a Bean Validation failure.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    public static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    public static final String MALFORMED_REQUEST = "MALFORMED_REQUEST";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Paths whose next segment is a secret token (NFR-008). A problem's {@code instance} is normally
     * the request path; for these the token is replaced with {@value #REDACTED_SEGMENT}, so an error
     * response never repeats it.
     */
    static final List<String> SECRET_PATH_PREFIXES = List.of(
        "/api/v1/auth/password-reset/",
        "/api/v1/invitations/");
    static final String REDACTED_SEGMENT = "REDACTED";

    @ExceptionHandler(ServeflowException.class)
    ResponseEntity<ProblemDetail> handleServeflow(ServeflowException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getDetail());
        problem.setProperty("code", ex.getCode());
        if (ex instanceof ValidationFailedException validation) {
            problem.setTitle("Validation failed");
            problem.setProperty("errors", validation.getErrors());
        }
        problem.setInstance(instanceOf(request));
        return ResponseEntity.status(ex.getStatus()).headers(ex.getHeaders()).body(problem);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        String correlationId = UUID.randomUUID().toString();
        log.error("Unhandled error [correlationId={}]", correlationId, ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        problem.setProperty("code", INTERNAL_ERROR);
        problem.setProperty("correlationId", correlationId);
        problem.setInstance(instanceOf(request));
        return problem;
    }

    /**
     * The request path as the problem's {@code instance}, with secret tokens redacted; {@code null}
     * (no {@code instance}) if the path is not a valid URI.
     */
    static @Nullable URI instanceOf(HttpServletRequest request) {
        String path = redactedPath(request.getRequestURI());
        if (path == null) {
            return null;
        }
        try {
            return URI.create(path);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /**
     * {@code path} with the segment after a {@link #SECRET_PATH_PREFIXES secret prefix} replaced by
     * {@value #REDACTED_SEGMENT}, e.g. {@code /api/v1/invitations/REDACTED/accept}. Used for every
     * error body that names the request path, including the 401 from
     * {@link ProblemDetailsAuthenticationEntryPoint}.
     */
    static @Nullable String redactedPath(@Nullable String path) {
        if (path == null) {
            return null;
        }
        for (String prefix : SECRET_PATH_PREFIXES) {
            if (path.startsWith(prefix)) {
                int end = path.indexOf('/', prefix.length());
                return prefix + REDACTED_SEGMENT + (end < 0 ? "" : path.substring(end));
            }
        }
        return path;
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), messageOf(error));
        }
        for (ObjectError error : ex.getBindingResult().getGlobalErrors()) {
            errors.putIfAbsent(error.getObjectName(), messageOf(error));
        }
        return validationFailed(ex, errors, headers, request);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        MismatchedInputException mismatch = findCause(ex, MismatchedInputException.class);
        if (mismatch != null) {
            String path = pathOf(mismatch.getPath());
            if (!path.isEmpty()) {
                String message = mismatch instanceof UnrecognizedPropertyException
                    ? "is not a known field"
                    : "must be " + describe(mismatch.getTargetType());
                return validationFailed(ex, Map.of(path, message), headers, request);
            }
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST, "The request body is missing or is not valid JSON.");
        problem.setProperty("code", MALFORMED_REQUEST);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    /**
     * Gives framework-generated problem details (405, 415, …) a stable {@code code} too. Done here
     * rather than in {@code handleExceptionInternal}, which receives a {@code null} body for those.
     */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail problem
                && (problem.getProperties() == null || !problem.getProperties().containsKey("code"))) {
            HttpStatus resolved = HttpStatus.resolve(statusCode.value());
            problem.setProperty("code", resolved != null ? resolved.name() : "HTTP_" + statusCode.value());
        }
        if (body instanceof ProblemDetail problem && problem.getInstance() == null
                && request instanceof ServletWebRequest servlet) {
            problem.setInstance(instanceOf(servlet.getRequest()));
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    private @Nullable ResponseEntity<Object> validationFailed(
            Exception ex, Map<String, String> errors, HttpHeaders headers, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST, "One or more fields are invalid.");
        problem.setTitle("Validation failed");
        problem.setProperty("code", VALIDATION_FAILED);
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    private static String messageOf(ObjectError error) {
        return error.getDefaultMessage() != null ? error.getDefaultMessage() : "is invalid";
    }

    /** {@code [owner, email]} → {@code owner.email}; array indexes as {@code items[0]}. */
    private static String pathOf(List<JacksonException.Reference> references) {
        StringBuilder path = new StringBuilder();
        for (JacksonException.Reference ref : references) {
            if (ref.getPropertyName() != null) {
                if (!path.isEmpty()) {
                    path.append('.');
                }
                path.append(ref.getPropertyName());
            } else if (ref.getIndex() >= 0) {
                path.append('[').append(ref.getIndex()).append(']');
            }
        }
        return path.toString();
    }

    private static String describe(@Nullable Class<?> type) {
        if (type == null) {
            return "a valid value";
        }
        if (type == BigDecimal.class || type == BigInteger.class || Number.class.isAssignableFrom(type)
                || type == int.class || type == long.class || type == double.class || type == float.class
                || type == short.class) {
            return "a number";
        }
        if (type == Boolean.class || type == boolean.class) {
            return "true or false";
        }
        if (type == String.class || type == UUID.class) {
            return "a string";
        }
        if (type.isArray() || Iterable.class.isAssignableFrom(type)) {
            return "a list";
        }
        if (type.isEnum()) {
            return "one of the allowed values";
        }
        return "an object";
    }

    private static <T extends Throwable> @Nullable T findCause(Throwable ex, Class<T> type) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (type.isInstance(t)) {
                return type.cast(t);
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return null;
    }
}
