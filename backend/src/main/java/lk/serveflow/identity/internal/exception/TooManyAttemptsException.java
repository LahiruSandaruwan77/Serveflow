package lk.serveflow.identity.internal.exception;

import java.time.Duration;

import lk.serveflow.shared.exception.ServeflowException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

/** 429 {@code TOO_MANY_ATTEMPTS} with {@code Retry-After} in whole seconds (NFR-029). */
public class TooManyAttemptsException extends ServeflowException {

    public static final String CODE = "TOO_MANY_ATTEMPTS";

    /** For login. */
    public TooManyAttemptsException(Duration retryAfter) {
        this(retryAfter, "Too many failed login attempts. Try again later.");
    }

    private TooManyAttemptsException(Duration retryAfter, String detail) {
        super(HttpStatus.TOO_MANY_REQUESTS, CODE, detail);
        withHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds(retryAfter)));
    }

    /** For a password change after too many wrong current passwords (FR-071). */
    public static TooManyAttemptsException forPasswordChange(Duration retryAfter) {
        return new TooManyAttemptsException(retryAfter, "Too many incorrect current passwords. Try again later.");
    }

    /** Rounded up, and at least 1, so a client never retries before the lock has ended. */
    static long retryAfterSeconds(Duration retryAfter) {
        long seconds = retryAfter.getSeconds() + (retryAfter.getNano() > 0 ? 1 : 0);
        return Math.max(1, seconds);
    }
}
