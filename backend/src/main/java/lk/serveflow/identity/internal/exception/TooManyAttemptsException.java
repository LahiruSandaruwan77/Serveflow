package lk.serveflow.identity.internal.exception;

import java.time.Duration;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

/** 429 {@code TOO_MANY_ATTEMPTS} with {@code Retry-After} in whole seconds (NFR-029). */
public class TooManyAttemptsException extends ServeflowException {

    public static final String CODE = "TOO_MANY_ATTEMPTS";

    public TooManyAttemptsException(Duration retryAfter) {
        super(HttpStatus.TOO_MANY_REQUESTS, CODE, "Too many failed login attempts. Try again later.");
        withHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds(retryAfter)));
    }

    /** Rounded up, and at least 1, so a client never retries before the lock has ended. */
    static long retryAfterSeconds(Duration retryAfter) {
        long seconds = retryAfter.getSeconds() + (retryAfter.getNano() > 0 ? 1 : 0);
        return Math.max(1, seconds);
    }
}
