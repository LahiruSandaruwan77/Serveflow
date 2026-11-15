package lk.serveflow.shared.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Application settings under the {@code serveflow.*} prefix.
 *
 * @param cors allowed browser origins for the frontend (NFR-030)
 */
@ConfigurationProperties(prefix = "serveflow")
public record ServeflowProperties(Cors cors) {

    public record Cors(List<String> allowedOrigins) {
    }
}
