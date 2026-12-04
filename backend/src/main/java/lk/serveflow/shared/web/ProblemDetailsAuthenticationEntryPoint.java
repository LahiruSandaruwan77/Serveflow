package lk.serveflow.shared.web;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import tools.jackson.databind.json.JsonMapper;

/**
 * 401 {@code UNAUTHORIZED} as RFC 9457 problem details (ADR-13) for a missing, expired, tampered or
 * otherwise invalid access token. Replaces Spring Security's empty 401 body.
 *
 * <p>The body is the same whatever the reason, so it reveals nothing about why a token was rejected.
 * {@code WWW-Authenticate: Bearer} follows RFC 6750.
 */
public class ProblemDetailsAuthenticationEntryPoint implements AuthenticationEntryPoint {

    public static final String CODE = "UNAUTHORIZED";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("type", "about:blank");
        problem.put("title", HttpStatus.UNAUTHORIZED.getReasonPhrase());
        problem.put("status", HttpStatus.UNAUTHORIZED.value());
        problem.put("detail", "Authentication is required. Log in or refresh the access token.");
        // A token in the path (invitation accept with a bad access token) is never echoed back.
        problem.put("instance", GlobalExceptionHandler.redactedPath(request.getRequestURI()));
        problem.put("code", CODE);

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(JSON.writeValueAsString(problem));
    }
}
