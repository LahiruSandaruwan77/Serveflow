package lk.serveflow.tenancy.internal.controller;

import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.PASSWORD;
import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.URL;
import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.json;
import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.jsonValue;
import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.rowCounts;
import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.validRequest;
import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.with;
import static lk.serveflow.tenancy.internal.controller.RegistrationTestSupport.without;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import lk.serveflow.DatabaseCleaner;
import lk.serveflow.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * {@code POST /api/v1/auth/register} through HTTP against PostgreSQL (FR-009, UC-01, NFR-007, issue #14).
 *
 * <p>Not {@code @Transactional}: the registration commits for real, so the tables are emptied
 * around each test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RegistrationControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder passwordEncoder;

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        DatabaseCleaner.truncateAll(jdbc);
    }

    // ---------------------------------------------------------------- success

    @Test
    void registersUserTenantMembershipRestaurantBranchAndAuditEntry_FR009() throws Exception {
        String body = register(with(validRequest(), "owner.email", "  Nimal@Example.LK "))
            .andExpect(status().isCreated())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.tenantSlug").value("perera-foods"))
            .andReturn().getResponse().getContentAsString();

        UUID userId = UUID.fromString(jsonValue(body, "userId"));
        UUID tenantId = UUID.fromString(jsonValue(body, "tenantId"));
        UUID restaurantId = UUID.fromString(jsonValue(body, "restaurantId"));
        UUID branchId = UUID.fromString(jsonValue(body, "branchId"));

        Map<String, Object> user = jdbc.queryForMap(
            "select email::text as email, full_name, phone, status, password_hash from users where id = ?", userId);
        assertThat(user.get("email")).isEqualTo("nimal@example.lk");
        assertThat(user.get("full_name")).isEqualTo("Nimal Perera");
        assertThat(user.get("phone")).isEqualTo("+94771234567");
        assertThat(user.get("status")).isEqualTo("ACTIVE");
        String hash = (String) user.get("password_hash");
        assertThat(hash).startsWith("$2").contains("$12$").isNotEqualTo(PASSWORD);   // NFR-002: bcrypt cost 12
        assertThat(passwordEncoder.matches(PASSWORD, hash)).isTrue();

        Map<String, Object> tenant = jdbc.queryForMap("select * from tenants where id = ?", tenantId);
        assertThat(tenant.get("name")).isEqualTo("Perera Foods");
        assertThat(tenant.get("slug")).isEqualTo("perera-foods");
        assertThat(tenant.get("status")).isEqualTo("ACTIVE");
        assertThat(tenant.get("currency_code")).isEqualTo("LKR");
        assertThat(tenant.get("timezone")).isEqualTo("Asia/Colombo");

        Map<String, Object> membership = jdbc.queryForMap("select * from tenant_memberships where tenant_id = ?", tenantId);
        assertThat(membership.get("user_id")).isEqualTo(userId);
        assertThat(membership.get("role")).isEqualTo("OWNER");
        assertThat(membership.get("all_branches")).isEqualTo(true);
        assertThat(membership.get("status")).isEqualTo("ACTIVE");

        Map<String, Object> restaurant = jdbc.queryForMap("select * from restaurants where id = ?", restaurantId);
        assertThat(restaurant.get("tenant_id")).isEqualTo(tenantId);
        assertThat(restaurant.get("name")).isEqualTo("Burger House");
        assertThat(restaurant.get("description")).isEqualTo("Smash burgers");

        Map<String, Object> branch = jdbc.queryForMap("select * from branches where id = ?", branchId);
        assertThat(branch.get("tenant_id")).isEqualTo(tenantId);
        assertThat(branch.get("restaurant_id")).isEqualTo(restaurantId);
        assertThat(branch.get("name")).isEqualTo("Colombo 07");
        assertThat(branch.get("code")).isEqualTo("CMB");
        assertThat(branch.get("address")).isEqualTo("12 Ward Place, Colombo 07");
        assertThat(branch.get("phone")).isEqualTo("+94112345678");
        assertThat(branch.get("timezone")).isEqualTo("Asia/Colombo");
        assertThat(branch.get("service_charge_rate")).isEqualTo(new BigDecimal("0.1000"));
        assertThat(branch.get("tax_rate")).isEqualTo(new BigDecimal("0.1800"));

        // FR-068
        Map<String, Object> audit = jdbc.queryForMap("""
            select action, tenant_id, actor_user_id, entity_type, entity_id, host(ip_address) as ip,
                   details ->> 'tenantId' as d_tenant, details ->> 'userId' as d_user,
                   details ->> 'restaurantId' as d_restaurant, details ->> 'branchId' as d_branch
            from audit_logs""");
        assertThat(audit.get("action")).isEqualTo("TENANT_REGISTERED");
        assertThat(audit.get("tenant_id")).isEqualTo(tenantId);
        assertThat(audit.get("actor_user_id")).isEqualTo(userId);
        assertThat(audit.get("entity_type")).isEqualTo("TENANT");
        assertThat(audit.get("entity_id")).isEqualTo(tenantId);
        assertThat(audit.get("ip")).isEqualTo("127.0.0.1");
        assertThat(audit.get("d_tenant")).isEqualTo(tenantId.toString());
        assertThat(audit.get("d_user")).isEqualTo(userId.toString());
        assertThat(audit.get("d_restaurant")).isEqualTo(restaurantId.toString());
        assertThat(audit.get("d_branch")).isEqualTo(branchId.toString());

        assertThat(rowCounts(jdbc)).containsOnly(
            Map.entry("users", 1), Map.entry("tenants", 1), Map.entry("tenant_memberships", 1),
            Map.entry("restaurants", 1), Map.entry("branches", 1), Map.entry("audit_logs", 1));
    }

    @Test
    void appliesDefaultsWhenOptionalFieldsAreOmitted_BR017() throws Exception {
        Map<String, Object> request = validRequest();
        without(request, "business.currencyCode");
        without(request, "business.timezone");
        without(request, "branch.serviceChargeRate");
        with(request, "branch.taxRate", null);
        without(request, "owner.phone");
        without(request, "restaurant.description");
        without(request, "branch.address");
        without(request, "branch.phone");

        String body = register(request).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

        Map<String, Object> tenant = jdbc.queryForMap("select * from tenants where id = ?::uuid", jsonValue(body, "tenantId"));
        assertThat(tenant.get("currency_code")).isEqualTo("LKR");
        assertThat(tenant.get("timezone")).isEqualTo("Asia/Colombo");
        Map<String, Object> branch = jdbc.queryForMap("select * from branches where id = ?::uuid", jsonValue(body, "branchId"));
        assertThat(branch.get("timezone")).isEqualTo("Asia/Colombo");
        assertThat(branch.get("service_charge_rate")).isEqualTo(new BigDecimal("0.0000"));
        assertThat(branch.get("tax_rate")).isEqualTo(new BigDecimal("0.0000"));
        assertThat(branch.get("address")).isNull();
    }

    @Test
    void branchTimezoneFollowsTenantTimezone_BR017() throws Exception {
        Map<String, Object> request = with(validRequest(), "business.timezone", "Asia/Dubai");
        with(request, "business.currencyCode", "AED");

        String body = register(request).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

        assertThat(jdbc.queryForObject("select currency_code from tenants", String.class)).isEqualTo("AED");
        assertThat(jdbc.queryForObject("select timezone from branches where id = ?::uuid", String.class,
            jsonValue(body, "branchId"))).isEqualTo("Asia/Dubai");
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"lkr", " usd ", "Aed"})
    void currencyCodeIsTrimmedAndUpperCasedBeforeValidationAndStorage(String input) throws Exception {
        register(with(validRequest(), "business.currencyCode", input)).andExpect(status().isCreated());

        assertThat(jdbc.queryForObject("select currency_code from tenants", String.class))
            .isEqualTo(input.trim().toUpperCase(java.util.Locale.ROOT));
    }

    @Test
    void branchCodeIsUpperCasedBeforeValidationAndStorage() throws Exception {
        register(with(validRequest(), "branch.code", "  cmb-07 ")).andExpect(status().isCreated());

        assertThat(jdbc.queryForObject("select code from branches", String.class)).isEqualTo("CMB-07");
    }

    @Test
    void responseNeverContainsThePasswordOrItsHash_NFR002() throws Exception {
        String body = register(validRequest()).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String hash = jdbc.queryForObject("select password_hash from users", String.class);

        assertThat(body).doesNotContain(PASSWORD).doesNotContain(hash).doesNotContainIgnoringCase("password")
            .doesNotContain("$2a$").doesNotContain("$2b$").doesNotContain("$2y$");
    }

    // ---------------------------------------------------------------- slugs

    @Test
    void slugCollisionGetsNumericSuffix_FR010() throws Exception {
        register(validRequest()).andExpect(status().isCreated());
        register(with(validRequest(), "owner.email", "other@example.lk"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tenantSlug").value("perera-foods-2"));
        register(with(validRequest(), "owner.email", "third@example.lk"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tenantSlug").value("perera-foods-3"));
    }

    @ParameterizedTest
    @MethodSource("nonLatinBusinessNames")
    void sinhalaAndTamilBusinessNamesGetAValidFallbackSlug(String businessName) throws Exception {
        register(with(validRequest(), "business.name", businessName))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tenantSlug").value(org.hamcrest.Matchers.matchesPattern("^restaurant-[a-z0-9]{6}$")));

        assertThat(jdbc.queryForObject("select name from tenants", String.class)).isEqualTo(businessName);
    }

    static Stream<String> nonLatinBusinessNames() {
        return Stream.of("පෙරේරා ආහාර", "பெரேரா உணவகம்");
    }

    // ---------------------------------------------------------------- duplicate email

    @Test
    void duplicateEmailDifferingOnlyInCaseReturns409AndCreatesNothing() throws Exception {
        register(validRequest()).andExpect(status().isCreated());
        Map<String, Integer> before = rowCounts(jdbc);

        Map<String, Object> second = with(validRequest(), "owner.email", "NIMAL@EXAMPLE.LK");
        with(second, "business.name", "Another Business");
        register(second)
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"))
            .andExpect(jsonPath("$.status").value(409));

        assertThat(rowCounts(jdbc)).isEqualTo(before);
        assertThat(jdbc.queryForObject("select count(*) from tenants where name = 'Another Business'", Integer.class)).isZero();
    }

    // ---------------------------------------------------------------- validation (NFR-007)

    @ParameterizedTest(name = "{0} = {1}")
    @MethodSource("invalidFields")
    void invalidFieldReturns400WithFieldPath(String path, Object value) throws Exception {
        register(with(validRequest(), path, value))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors", aMapWithSize(1)))
            .andExpect(jsonPath("$.errors['" + path + "']").isString());

        assertNothingCreated();
    }

    static Stream<Arguments> invalidFields() {
        String longText = "x".repeat(151);
        return Stream.of(
            // invalid email
            Arguments.of("owner.email", "not-an-email"),
            Arguments.of("owner.email", ""),
            // password under 8 characters; over 72 UTF-8 bytes (25 Sinhala letters = 75 bytes)
            Arguments.of("owner.password", "short"),
            Arguments.of("owner.password", "අ".repeat(25)),
            Arguments.of("owner.password", "a".repeat(73)),
            Arguments.of("owner.password", null),
            // missing or too-long required names
            Arguments.of("owner.fullName", " "),
            Arguments.of("owner.fullName", longText),
            Arguments.of("business.name", null),
            Arguments.of("restaurant.name", ""),
            Arguments.of("branch.name", null),
            // unknown currency or timezone
            Arguments.of("business.currencyCode", "ABC"),
            Arguments.of("business.currencyCode", "lk"),
            Arguments.of("business.currencyCode", ""),
            Arguments.of("business.timezone", "Mars/Olympus_Mons"),
            Arguments.of("business.timezone", "+05:30"),
            // branch code
            Arguments.of("branch.code", "C"),
            Arguments.of("branch.code", "CMB 07"),
            Arguments.of("branch.code", "A".repeat(21)),
            Arguments.of("branch.code", null),
            // rates outside 0-1
            Arguments.of("branch.serviceChargeRate", 1.5),
            Arguments.of("branch.taxRate", -0.01),
            Arguments.of("branch.taxRate", 0.12345),
            // missing sections
            Arguments.of("owner", null),
            Arguments.of("branch", null));
    }

    @Test
    void passwordOf72BytesIsAccepted() throws Exception {
        register(with(validRequest(), "owner.password", "අ".repeat(24))).andExpect(status().isCreated());
    }

    @Test
    void reportsEveryInvalidFieldAtOnce() throws Exception {
        Map<String, Object> request = with(validRequest(), "owner.email", "nope");
        with(request, "branch.code", "!");
        with(request, "business.currencyCode", "XYZ");

        register(request)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors", aMapWithSize(3)))
            .andExpect(jsonPath("$.errors['owner.email']").exists())
            .andExpect(jsonPath("$.errors['branch.code']").exists())
            .andExpect(jsonPath("$.errors['business.currencyCode']").exists());
    }

    @Test
    void unknownFieldReturnsValidationFailedWithItsPath() throws Exception {
        // branch.email / branch.timezone are deliberately not part of the contract (issue #14).
        register(with(validRequest(), "branch.email", "branch@example.lk"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors['branch.email']").value("is not a known field"));

        register(with(validRequest(), "branch.timezone", "Asia/Colombo"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors['branch.timezone']").value("is not a known field"));

        assertNothingCreated();
    }

    @Test
    void wrongJsonTypeReturnsValidationFailedWithItsPath() throws Exception {
        register(with(validRequest(), "branch.taxRate", "eighteen percent"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors['branch.taxRate']").value("must be a number"));

        register(with(validRequest(), "owner", "Nimal"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors['owner']").value("must be an object"));

        assertNothingCreated();
    }

    @Test
    void unparseableJsonReturnsMalformedRequest() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{\"owner\": {"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
            .andExpect(jsonPath("$.errors").doesNotExist());

        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

        assertNothingCreated();
    }

    @Test
    void frameworkErrorsAlsoCarryACode() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.TEXT_PLAIN).content("hello"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    // ----------------------------------------------------------------

    private ResultActions register(Object body) throws Exception {
        return mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private void assertNothingCreated() {
        assertThat(rowCounts(jdbc).values()).containsOnly(0);
    }
}
