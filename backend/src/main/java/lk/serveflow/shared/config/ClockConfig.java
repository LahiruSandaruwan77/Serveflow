package lk.serveflow.shared.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The one source of "now" for expiry calculations (tokens, login throttling), so tests can move
 * time forward instead of sleeping. UTC (ADR-07).
 */
@Configuration
public class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
