package lk.serveflow.tenancy.internal.controller;

import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.URL;
import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.json;
import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.rowCounts;
import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.validRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import lk.serveflow.DatabaseCleaner;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.tenancy.internal.model.Branch;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * NFR-014: if a late step fails, the whole registration rolls back. The branch insert (after the
 * user, tenant, membership and restaurant) is made to fail.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RegistrationRollbackTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoSpyBean
    BranchRepository branches;

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        DatabaseCleaner.truncateAll(jdbc);
    }

    @Test
    void failureWhileSavingBranchLeavesNoRowsBehind_NFR014() throws Exception {
        doThrow(new IllegalStateException("simulated failure: secret-internal-detail"))
            .when(branches).save(any(Branch.class));

        String body = mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json(validRequest())))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
            .andExpect(jsonPath("$.correlationId").isString())
            .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("secret-internal-detail").doesNotContain("IllegalStateException");
        assertThat(rowCounts(jdbc).values()).containsOnly(0);
    }
}
