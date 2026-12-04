package lk.serveflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base for HTTP tests of login, refresh, logout and access tokens (issue #15) against PostgreSQL.
 *
 * <p>Not {@code @Transactional}: requests commit for real, so tables are emptied around each test.
 * The {@link MutableClock} is reset to the real time before each test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthTestConfiguration.class)
public abstract class AuthIntegrationTest {

    public static final String PASSWORD = "correct-horse-1";
    public static final String COOKIE = "sf_refresh";
    public static final String LOGIN = "/api/v1/auth/login";
    public static final String REFRESH = "/api/v1/auth/refresh";
    public static final String LOGOUT = "/api/v1/auth/logout";
    public static final String ME = "/api/v1/me";
    public static final String ME_PASSWORD = "/api/v1/me/password";
    public static final String PASSWORD_RESET = "/api/v1/auth/password-reset/{token}";

    protected static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Pattern REFRESH_COOKIE = Pattern.compile("(?:^|;\\s*)" + COOKIE + "=([^;]*)");

    /** BCrypt(12) of {@link #PASSWORD}, computed once: hashing costs ~250 ms. */
    private static volatile String passwordHash;

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected MutableClock clock;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        DatabaseCleaner.truncateAll(jdbc);
    }

    /** Microseconds, like PostgreSQL's {@code timestamptz}, so stored instants compare exactly. */
    @BeforeEach
    void resetClock() {
        clock.set(Instant.now().truncatedTo(ChronoUnit.MICROS));
    }

    /** {@code Set-Cookie} that deletes {@code sf_refresh}: same path and attributes, {@code Max-Age=0}. */
    public static ResultMatcher refreshCookieCleared() {
        return result -> {
            List<String> cookies = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
            assertThat(cookies).hasSize(1);
            assertThat(cookies.get(0))
                .startsWith(COOKIE + "=;")
                .contains("; Path=/api/v1/auth")
                .contains("; Max-Age=0")
                .contains("; Secure")
                .contains("; HttpOnly")
                .contains("; SameSite=Strict");
        };
    }

    /** Tokens from a successful login or refresh. */
    public record Session(String accessToken, String refreshToken, String setCookie) {
    }

    // ------------------------------------------------------------------ data

    protected UUID createUser(String email) {
        return createUser(email, "ACTIVE");
    }

    protected UUID createUser(String email, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            insert into users (id, email, password_hash, full_name, status)
            values (?, ?, ?, ?, ?)
            """, id, email, passwordHash(), "Nimal Perera", status);
        return id;
    }

    protected String passwordHash() {
        if (passwordHash == null) {
            passwordHash = passwordEncoder.encode(PASSWORD);
        }
        return passwordHash;
    }

    protected void setUserStatus(UUID userId, String status) {
        jdbc.update("update users set status = ? where id = ?", status, userId);
    }

    /** Nothing in the application sets the flag yet (FR-071), so tests set it directly. */
    protected void setMustChangePassword(UUID userId, boolean mustChange) {
        jdbc.update("update users set must_change_password = ? where id = ?", mustChange, userId);
    }

    protected boolean mustChangePassword(UUID userId) {
        return jdbc.queryForObject("select must_change_password from users where id = ?", Boolean.class, userId);
    }

    protected String storedPasswordHash(UUID userId) {
        return jdbc.queryForObject("select password_hash from users where id = ?", String.class, userId);
    }

    protected boolean passwordMatches(String rawPassword, String hash) {
        return passwordEncoder.matches(rawPassword, hash);
    }

    // -------------------------------------------------------------- requests

    protected ResultActions loginRequest(String email, String password) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", email);
        body.put("password", password);
        return mvc.perform(post(LOGIN)
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.USER_AGENT, "JUnit")
            .content(JSON.writeValueAsString(body)));
    }

    /** Logs in with {@link #PASSWORD} and expects success. */
    protected Session login(String email) throws Exception {
        return session(loginRequest(email, PASSWORD).andExpect(status().isOk()).andReturn());
    }

    protected ResultActions refresh(String refreshToken) throws Exception {
        var request = post(REFRESH).header(HttpHeaders.USER_AGENT, "JUnit");
        if (refreshToken != null) {
            request.cookie(new Cookie(COOKIE, refreshToken));
        }
        return mvc.perform(request);
    }

    protected ResultActions logout(String refreshToken) throws Exception {
        var request = post(LOGOUT);
        if (refreshToken != null) {
            request.cookie(new Cookie(COOKIE, refreshToken));
        }
        return mvc.perform(request);
    }

    /** {@code POST /me/password}; {@code accessToken} may be {@code null} to send none. */
    protected ResultActions changePassword(String accessToken, String currentPassword, String newPassword)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("currentPassword", currentPassword);
        body.put("newPassword", newPassword);
        var request = post(ME_PASSWORD)
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.USER_AGENT, "JUnit")
            .content(JSON.writeValueAsString(body));
        if (accessToken != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        }
        return mvc.perform(request);
    }

    /** {@code POST /auth/password-reset/{token}} without an access token. */
    protected ResultActions resetPassword(String token, String newPassword) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("newPassword", newPassword);
        return mvc.perform(post(PASSWORD_RESET, token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(JSON.writeValueAsString(body)));
    }

    protected ResultActions me(String accessToken) throws Exception {
        var request = get(ME);
        if (accessToken != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        }
        return mvc.perform(request);
    }

    // --------------------------------------------------------------- parsing

    protected static Session session(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        return new Session(JSON.readTree(body).get("accessToken").asString(), refreshTokenFrom(setCookie), setCookie);
    }

    /** The {@code sf_refresh} value of a {@code Set-Cookie} header. */
    public static String refreshTokenFrom(String setCookie) {
        Matcher matcher = REFRESH_COOKIE.matcher(setCookie == null ? "" : setCookie);
        if (!matcher.find()) {
            throw new AssertionError("No " + COOKIE + " cookie in: " + setCookie);
        }
        return matcher.group(1);
    }

    /** The decoded payload of a JWT (no signature check). */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> jwtClaims(String jwt) {
        String payload = jwt.split("\\.")[1];
        String json = new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8);
        return JSON.readValue(json, Map.class);
    }
}
