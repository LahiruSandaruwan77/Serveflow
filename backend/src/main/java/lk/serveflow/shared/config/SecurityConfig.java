package lk.serveflow.shared.config;

import java.util.List;

import lk.serveflow.shared.web.ProblemDetailsAuthenticationEntryPoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * API security: stateless, no sessions, no form login, no HTTP Basic, and no in-memory user.
 *
 * <p><b>Authentication (ADR-03).</b> Protected endpoints need {@code Authorization: Bearer <jwt>},
 * validated by Spring Security's resource-server support with the {@link JwtConfig} decoder. The
 * token carries only the user id, so it grants no authorities: roles, memberships and statuses are
 * read from the database. Missing or invalid tokens get a 401 {@code UNAUTHORIZED} problem detail
 * from {@link ProblemDetailsAuthenticationEntryPoint}.
 *
 * <p><b>Public paths.</b> Two kinds of path need no token:
 * <ul>
 *   <li>{@link #PUBLIC_PATHS} ignore any {@code Authorization} header, so a stale access token sent
 *       to {@code /auth/login}, {@code /auth/refresh} or an invitation preview cannot block it.</li>
 *   <li>{@link #TOKEN_OPTIONAL_PATHS} (accepting an invitation, FR-074) work without a token, but
 *       <em>read</em> one when it is sent: no header means an anonymous caller, a valid token
 *       identifies the user, and an invalid or expired token gets the usual 401
 *       {@code UNAUTHORIZED}, as on any protected endpoint.</li>
 * </ul>
 *
 * <p><b>CSRF is disabled on purpose.</b> The API is stateless and authenticates with a bearer token
 * that a browser never attaches on its own. The only cookie is the refresh token, which is
 * {@code SameSite=Strict} and scoped to {@code Path=/api/v1/auth}, so a cross-site page cannot make
 * the browser send it, and the refresh response (the new access token) cannot be read cross-origin
 * because of the CORS allow-list.
 *
 * <p><b>Tenant access (ADR-02).</b> This chain only authenticates. For
 * {@code /api/v1/tenants/{tenantId}/**}, the tenancy module's {@code TenantContextInterceptor} then
 * resolves the caller's membership, role, branches and tenant status from the database on every
 * request, and services check roles and branches through {@code tenancy.api.TenantAccess}. It is a
 * Spring MVC interceptor rather than a filter here so that its errors go through
 * {@code GlobalExceptionHandler} and share the problem-details format (ADR-13).
 */
@Configuration
public class SecurityConfig {

    private static final PathPatternRequestMatcher.Builder PATHS = PathPatternRequestMatcher.withDefaults();

    /** Open to everyone; the {@code Authorization} header is ignored. */
    static final RequestMatcher PUBLIC_PATHS = new OrRequestMatcher(
        PATHS.matcher("/actuator/health/**"),
        PATHS.matcher("/api/v1/auth/**"),
        PATHS.matcher("/api/v1/public/**"),
        PATHS.matcher(HttpMethod.GET, "/api/v1/invitations/*"),   // invitation preview (FR-074)
        PATHS.matcher("/ws/**"),   // STOMP CONNECT frames are authenticated by a channel interceptor
        PATHS.matcher("/v3/api-docs/**"),
        PATHS.matcher("/swagger-ui/**"),
        PATHS.matcher("/swagger-ui.html"));

    /** Open to everyone, but a bearer token is read (and must be valid) when one is sent. */
    static final RequestMatcher TOKEN_OPTIONAL_PATHS = new OrRequestMatcher(
        PATHS.matcher(HttpMethod.POST, "/api/v1/invitations/*/accept"));   // FR-074: new or existing account

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        AuthenticationEntryPoint entryPoint = new ProblemDetailsAuthenticationEntryPoint();
        http
            .csrf(csrf -> csrf.disable())          // see class Javadoc
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(basic -> basic.disable())
            .formLogin(form -> form.disable())
            .logout(logout -> logout.disable())    // POST /api/v1/auth/logout is our own endpoint
            .requestCache(cache -> cache.disable())
            .oauth2ResourceServer(oauth -> oauth
                .bearerTokenResolver(bearerTokenResolver())
                .authenticationEntryPoint(entryPoint)
                .jwt(jwt -> jwt.jwtAuthenticationConverter(noAuthoritiesConverter())))
            .exceptionHandling(ex -> ex.authenticationEntryPoint(entryPoint))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(PUBLIC_PATHS, TOKEN_OPTIONAL_PATHS).permitAll()
                .anyRequest().authenticated());
        return http.build();
    }

    /**
     * Reads the bearer token from the {@code Authorization} header only, and not on
     * {@link #PUBLIC_PATHS}. {@link #TOKEN_OPTIONAL_PATHS} are not excluded, so their token is read.
     */
    static BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver header = new DefaultBearerTokenResolver();
        return request -> PUBLIC_PATHS.matches(request) ? null : header.resolve(request);
    }

    /** ADR-03: no roles in the token; authorities come from the database per request. */
    private static JwtAuthenticationConverter noAuthoritiesConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> List.of());
        return converter;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(ServeflowProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.cors().allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key"));
        config.setExposedHeaders(List.of("Retry-After"));
        config.setAllowCredentials(true);   // refresh-token cookie
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /** NFR-002: adaptive hashing, cost 12. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
