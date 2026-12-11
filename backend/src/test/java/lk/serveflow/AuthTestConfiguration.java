package lk.serveflow;

import java.time.Instant;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/**
 * PostgreSQL plus a {@link MutableClock} that replaces the application clock, so token expiry and
 * login throttling can be tested by moving time, and {@link AfterCommitEvents}, which records module
 * events as an after-commit listener. Every test that imports this shares one context.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import(TestcontainersConfiguration.class)
public class AuthTestConfiguration {

    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock(Instant.now());
    }

    /** Module events as an {@code AFTER_COMMIT} listener receives them (ADR-04). */
    @Bean
    AfterCommitEvents afterCommitEvents() {
        return new AfterCommitEvents();
    }
}
