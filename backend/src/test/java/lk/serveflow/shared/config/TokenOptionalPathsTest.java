package lk.serveflow.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.shared.testsupport.TenantIsolationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * {@link SecurityConfig}: public paths ignore the {@code Authorization} header, token-optional paths
 * (invitation accept, FR-074) read it (ADR-03, issue #31).
 */
class TokenOptionalPathsTest extends TenantIsolationTest {

    private static final String INVITATIONS = "/api/v1/tenants/{tenantId}/invitations";
    private static final String ACCEPT = "/api/v1/invitations/{token}/accept";

    private String issue(String email) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", email);
        body.put("role", "CASHIER");
        body.put("branchIds", List.of(branchA1));
        String json = performJson(Persona.OWNER_A, post(INVITATIONS, tenantA), body)
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String url = JSON.readTree(json).get("inviteUrl").asString();
        return url.substring(url.lastIndexOf('/') + 1);
    }

    private ResultActions accept(String token, String authorization, Map<String, Object> body) throws Exception {
        var request = post(ACCEPT, token);
        if (authorization != null) {
            request.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body));
        }
        return mvc.perform(request);
    }

    private static Map<String, Object> newAccount() {
        return Map.of("fullName", "Kamal Silva", "password", "kamal-password-1");
    }

    @Test
    void acceptWithoutAHeaderIsAnonymous() throws Exception {
        accept(issue("kamal@example.lk"), null, newAccount()).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("select count(*) from users where email = 'kamal@example.lk'", Integer.class))
            .isEqualTo(1);
    }

    @Test
    void acceptReadsAValidToken() throws Exception {
        String token = issue(Persona.NO_MEMBERSHIP.email);
        accept(token, "Bearer " + token(Persona.NO_MEMBERSHIP), null).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("select count(*) from tenant_memberships where user_id = ? and tenant_id = ?",
            Integer.class, userId(Persona.NO_MEMBERSHIP), tenantA)).isEqualTo(1);
    }

    @Test
    void acceptWithAnInvalidOrExpiredTokenIs401AndDoesNotEchoTheInvitationToken() throws Exception {
        String invitation = issue("kamal@example.lk");
        String valid = token(Persona.NO_MEMBERSHIP);

        for (String authorization : List.of("Bearer garbage", "Bearer " + valid.substring(0, valid.length() - 2))) {
            String body = accept(invitation, authorization, newAccount())
                .andExpect(problem(401, UNAUTHORIZED))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.instance").value("/api/v1/invitations/REDACTED/accept"))
                .andReturn().getResponse().getContentAsString();
            assertThat(body).doesNotContain(invitation);
        }

        clock.advance(Duration.ofMinutes(20));   // past the 15-minute access-token lifetime
        accept(invitation, "Bearer " + valid, newAccount()).andExpect(problem(401, UNAUTHORIZED));

        // Nothing was accepted: a bad token is never silently treated as anonymous.
        assertThat(jdbc.queryForObject("select count(*) from users where email = 'kamal@example.lk'", Integer.class))
            .isZero();
        assertThat(jdbc.queryForObject("select status from user_invitations", String.class)).isEqualTo("PENDING");
    }

    @Test
    void publicPathsStillIgnoreAStaleToken() throws Exception {
        mvc.perform(post(LOGIN).header(HttpHeaders.AUTHORIZATION, "Bearer garbage")
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("email", Persona.OWNER_A.email, "password", PASSWORD))))
            .andExpect(status().isOk());
        mvc.perform(get("/api/v1/invitations/{token}", issue("kamal@example.lk"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
            .andExpect(status().isOk());
    }

    @Test
    void otherMethodsOnInvitationPathsAreNotPublic() throws Exception {
        String token = UUID.randomUUID().toString();
        mvc.perform(post("/api/v1/invitations/{token}", token)).andExpect(problem(401, UNAUTHORIZED));
        mvc.perform(get(ACCEPT, token)).andExpect(problem(401, UNAUTHORIZED));
    }
}
