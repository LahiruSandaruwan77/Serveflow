package lk.serveflow.identity.internal.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Login throttling (NFR-029): after {@value #MAX_FAILURES} failed logins for the same normalised
 * email within {@link #WINDOW}, every login for that email is refused for {@link #LOCKOUT}, even
 * with the correct password. A successful login clears the count.
 *
 * <p><b>Per instance.</b> State is held in memory, so each application instance counts separately
 * and a restart forgets it. That is acceptable for the MVP's single instance; with several instances
 * this needs a shared store (e.g. a database table or Redis).
 *
 * <p><b>Known weakness: lockout as denial of service.</b> Keying by email alone lets anyone who knows
 * a user's email lock that user out for 15 minutes by sending five wrong passwords. Accepted for the
 * MVP. The later fix is to key by email + client IP (with a looser per-email limit) or to require a
 * CAPTCHA after repeated failures instead of locking.
 *
 * <p>Memory is bounded: once more than {@value #PRUNE_THRESHOLD} emails are tracked, entries with
 * no recent failure and no active lock are dropped. Concurrent failures for one email may briefly
 * exceed the limit by the number of in-flight requests; the lock still applies afterwards.
 */
@Component
public class LoginThrottle {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    static final Duration LOCKOUT = Duration.ofMinutes(15);
    static final int PRUNE_THRESHOLD = 10_000;

    private static final Logger log = LoggerFactory.getLogger(LoginThrottle.class);

    /** Failure times inside the window, or a lock. Immutable; replaced atomically per key. */
    private record State(List<Instant> failures, Instant lockedUntil) {
        boolean lockedAt(Instant now) {
            return lockedUntil != null && lockedUntil.isAfter(now);
        }

        boolean staleAt(Instant now) {
            return !lockedAt(now) && failures.stream().noneMatch(f -> f.isAfter(now.minus(WINDOW)));
        }
    }

    private final ConcurrentHashMap<String, State> states = new ConcurrentHashMap<>();
    private final Clock clock;

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** How long until this email may try again, or empty if it is not locked. */
    public Optional<Duration> lockedFor(String normalizedEmail) {
        Instant now = clock.instant();
        State state = states.get(normalizedEmail);
        if (state == null) {
            return Optional.empty();
        }
        if (state.lockedAt(now)) {
            return Optional.of(Duration.between(now, state.lockedUntil()));
        }
        if (state.lockedUntil() != null) {
            states.remove(normalizedEmail, state);   // lock has ended: start counting afresh
        }
        return Optional.empty();
    }

    /** Records a failed attempt; the {@value #MAX_FAILURES}th within the window starts the lock. */
    public void recordFailure(String normalizedEmail) {
        Instant now = clock.instant();
        if (states.size() > PRUNE_THRESHOLD) {
            states.values().removeIf(state -> state.staleAt(now));
        }
        State updated = states.compute(normalizedEmail, (key, state) -> {
            if (state != null && state.lockedAt(now)) {
                return state;
            }
            List<Instant> recent = new ArrayList<>();
            if (state != null) {
                state.failures().stream().filter(f -> f.isAfter(now.minus(WINDOW))).forEach(recent::add);
            }
            recent.add(now);
            if (recent.size() >= MAX_FAILURES) {
                return new State(List.of(), now.plus(LOCKOUT));
            }
            return new State(List.copyOf(recent), null);
        });
        if (updated.failures().isEmpty() && now.plus(LOCKOUT).equals(updated.lockedUntil())) {
            // No email in the log line: the audit log has it, with access control.
            log.warn("Login locked for {} after {} failed attempts", LOCKOUT, MAX_FAILURES);
        }
    }

    /** Clears the count after a successful login. */
    public void reset(String normalizedEmail) {
        states.remove(normalizedEmail);
    }

    /** Forgets every email. For tests, which share one application context. */
    public void clear() {
        states.clear();
    }

    int trackedEmails() {
        return states.size();
    }
}
