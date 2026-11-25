package lk.serveflow.identity.internal.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

class TooManyAttemptsExceptionTest {

    @Test
    void retryAfterIsWholeSecondsRoundedUpAndAtLeastOne() {
        assertThat(TooManyAttemptsException.retryAfterSeconds(Duration.ofMinutes(15))).isEqualTo(900);
        assertThat(TooManyAttemptsException.retryAfterSeconds(Duration.ofMillis(899_001))).isEqualTo(900);
        assertThat(TooManyAttemptsException.retryAfterSeconds(Duration.ofMillis(1))).isEqualTo(1);
        assertThat(TooManyAttemptsException.retryAfterSeconds(Duration.ZERO)).isEqualTo(1);
    }

    @Test
    void carriesTheRetryAfterHeader() {
        assertThat(new TooManyAttemptsException(Duration.ofSeconds(42)).getHeaders().getFirst(HttpHeaders.RETRY_AFTER))
            .isEqualTo("42");
    }
}
