package lk.serveflow.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import lk.serveflow.MutableClock;
import org.junit.jupiter.api.Test;

/** NFR-029: 5 failures within 15 minutes lock the email for 15 minutes. */
class LoginThrottleTest {

    private static final String EMAIL = "nimal@example.lk";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    private final LoginThrottle throttle = new LoginThrottle(clock);

    @Test
    void notLockedWithoutFailures() {
        assertThat(throttle.lockedFor(EMAIL)).isEmpty();
    }

    @Test
    void fourFailuresDoNotLockTheFifthDoes() {
        failTimes(4);
        assertThat(throttle.lockedFor(EMAIL)).isEmpty();

        throttle.recordFailure(EMAIL);
        assertThat(throttle.lockedFor(EMAIL)).contains(Duration.ofMinutes(15));
    }

    @Test
    void lockShrinksAndEndsAfter15MinutesThenCountsAfresh() {
        failTimes(5);
        clock.advance(Duration.ofMinutes(14).plusSeconds(30));
        assertThat(throttle.lockedFor(EMAIL)).contains(Duration.ofSeconds(30));

        clock.advance(Duration.ofSeconds(30));
        assertThat(throttle.lockedFor(EMAIL)).isEmpty();

        throttle.recordFailure(EMAIL);
        assertThat(throttle.lockedFor(EMAIL)).isEmpty();
    }

    @Test
    void failuresDuringTheLockDoNotExtendIt() {
        failTimes(5);
        clock.advance(Duration.ofMinutes(10));
        throttle.recordFailure(EMAIL);
        assertThat(throttle.lockedFor(EMAIL)).contains(Duration.ofMinutes(5));
    }

    @Test
    void failuresOutsideTheWindowAreForgotten() {
        failTimes(4);
        clock.advance(Duration.ofMinutes(15));
        throttle.recordFailure(EMAIL);
        assertThat(throttle.lockedFor(EMAIL)).isEmpty();
    }

    @Test
    void slidingWindowCountsOnlyRecentFailures() {
        failTimes(3);
        clock.advance(Duration.ofMinutes(10));
        failTimes(1);
        clock.advance(Duration.ofMinutes(6));   // the first three are now 16 minutes old
        failTimes(1);
        assertThat(throttle.lockedFor(EMAIL)).isEmpty();
    }

    @Test
    void resetClearsTheCount() {
        failTimes(4);
        throttle.reset(EMAIL);
        throttle.recordFailure(EMAIL);
        assertThat(throttle.lockedFor(EMAIL)).isEmpty();
    }

    @Test
    void emailsAreCountedSeparately() {
        failTimes(5);
        assertThat(throttle.lockedFor("other@example.lk")).isEmpty();
    }

    @Test
    void staleEntriesArePrunedOnceManyEmailsAreTracked() {
        for (int i = 0; i <= LoginThrottle.PRUNE_THRESHOLD; i++) {
            throttle.recordFailure("user" + i + "@example.lk");
        }
        assertThat(throttle.trackedEmails()).isEqualTo(LoginThrottle.PRUNE_THRESHOLD + 1);

        clock.advance(Duration.ofMinutes(16));
        throttle.recordFailure(EMAIL);
        assertThat(throttle.trackedEmails()).isEqualTo(1);
    }

    @Test
    void pruningKeepsActiveLocks() {
        for (int i = 0; i <= LoginThrottle.PRUNE_THRESHOLD; i++) {
            throttle.recordFailure("user" + i + "@example.lk");
        }
        clock.advance(Duration.ofMinutes(10));
        failTimes(5);                              // locked until minute 25
        clock.advance(Duration.ofMinutes(6));     // minute 16: the others are stale, our lock is not
        throttle.recordFailure("trigger@example.lk");

        assertThat(throttle.trackedEmails()).isEqualTo(2);
        assertThat(throttle.lockedFor(EMAIL)).contains(Duration.ofMinutes(9));
    }

    private void failTimes(int n) {
        for (int i = 0; i < n; i++) {
            throttle.recordFailure(EMAIL);
        }
    }
}
