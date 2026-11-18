package lk.serveflow.shared.exception;

import java.util.Objects;

import org.springframework.http.HttpStatus;

/**
 * Base for expected domain errors. {@code GlobalExceptionHandler} turns it into an RFC 9457 problem
 * detail with the given status and a stable {@code code} (ADR-13, SRS 5.2).
 *
 * <p>{@code detail} is shown to API clients, so it must never contain secrets, SQL or internal paths.
 */
public class ServeflowException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ServeflowException(HttpStatus status, String code, String detail) {
        super(detail);
        this.status = Objects.requireNonNull(status, "status");
        this.code = Objects.requireNonNull(code, "code");
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    /** The client-facing message. */
    public String getDetail() {
        return getMessage();
    }
}
