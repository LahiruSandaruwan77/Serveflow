package lk.serveflow.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;

/** Startup fails without a JWT secret of at least 32 bytes, and never prints the secret. */
class JwtConfigTest {

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(ServeflowProperties.class)
    static class Properties {
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(Properties.class, ClockConfig.class, JwtConfig.class);

    @Test
    void failsWhenTheSecretIsMissing() {
        runner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("JWT_SECRET");
        });
    }

    @Test
    void failsWhenTheSecretIsShorterThan32Bytes() {
        String secret = "a".repeat(31);
        runner.withPropertyValues("serveflow.auth.jwt-secret=" + secret).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause()
                .hasMessageContaining("at least 32 bytes")
                .message().doesNotContain(secret);
        });
    }

    @Test
    void countsBytesNotCharacters() {
        // 16 Sinhala characters are 48 UTF-8 bytes.
        runner.withPropertyValues("serveflow.auth.jwt-secret=" + "ස".repeat(16))
            .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void startsWith32Bytes() {
        runner.withPropertyValues("serveflow.auth.jwt-secret=" + "a".repeat(32)).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(JwtEncoder.class).hasSingleBean(JwtDecoder.class);
        });
    }

    @Test
    void propertiesToStringHidesTheSecret() {
        runner.withPropertyValues("serveflow.auth.jwt-secret=" + "s".repeat(40)).run(context ->
            assertThat(context.getBean(ServeflowProperties.class).toString()).doesNotContain("s".repeat(40)));
    }
}
