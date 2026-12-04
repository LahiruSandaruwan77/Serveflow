package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import lk.serveflow.shared.testsupport.StatementCounter;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * {@code GET /api/v1/tenants/{tenantId}/members} (FR-018, FR-019, NFR-011, SRS 2.5, SRS 5.2, issue #32).
 *
 * <p>Tenant A's seeded members: OWNER_A, MANAGER_A1, CASHIER_A1, CASHIER_A2, TWO_TENANT_CASHIER and
 * INACTIVE_MEMBER_A (an INACTIVE all-branches manager).
 */
class MemberListTest extends MemberTestSupport {

    private static final List<Persona> TENANT_A = List.of(Persona.OWNER_A, Persona.MANAGER_A1, Persona.CASHIER_A1,
        Persona.CASHIER_A2, Persona.TWO_TENANT_CASHIER, Persona.INACTIVE_MEMBER_A);

    private static List<String> emailsOf(Persona... personas) {
        return List.of(personas).stream().map(p -> p.email).toList();
    }

    @Test
    void ownerSeesEveryMemberIncludingInactiveOnes_FR018() throws Exception {
        JsonNode page = list(Persona.OWNER_A);

        assertThat(emails(page)).containsExactlyInAnyOrderElementsOf(
            TENANT_A.stream().map(p -> p.email).toList());
        assertThat(page.get("totalElements").asLong()).isEqualTo(6);
        assertThat(page.get("page").asInt()).isZero();
        assertThat(page.get("size").asInt()).isEqualTo(20);
        assertThat(page.get("totalPages").asInt()).isEqualTo(1);

        JsonNode cashier = item(page, Persona.CASHIER_A1);
        assertThat(cashier.propertyNames()).containsExactlyInAnyOrder("membershipId", "userId", "fullName", "email",
            "phone", "role", "allBranches", "branchIds", "status", "lastLoginAt");
        assertThat(cashier.get("membershipId").asString()).isEqualTo(membershipId(Persona.CASHIER_A1).toString());
        assertThat(cashier.get("userId").asString()).isEqualTo(userId(Persona.CASHIER_A1).toString());
        assertThat(cashier.get("fullName").asString()).isEqualTo("Nimal Perera");
        assertThat(cashier.get("role").asString()).isEqualTo("CASHIER");
        assertThat(cashier.get("allBranches").asBoolean()).isFalse();
        assertThat(cashier.get("branchIds").values()).extracting(JsonNode::asString).containsExactly(branchA1.toString());
        assertThat(cashier.get("status").asString()).isEqualTo("ACTIVE");
        assertThat(cashier.get("phone").isNull()).isTrue();
        assertThat(cashier.get("lastLoginAt").isNull()).isTrue();

        JsonNode owner = item(page, Persona.OWNER_A);
        assertThat(owner.get("allBranches").asBoolean()).isTrue();
        assertThat(owner.get("branchIds").isEmpty()).isTrue();
        assertThat(owner.get("lastLoginAt").isNull()).isFalse();   // logged in to make this request
        assertThat(item(page, Persona.INACTIVE_MEMBER_A).get("status").asString()).isEqualTo("INACTIVE");
    }

    @Test
    void phoneAndLastLoginComeFromTheUser() throws Exception {
        Instant lastLogin = Instant.parse("2026-11-22T08:15:00Z");
        jdbc.update("update users set phone = '+94771234567', last_login_at = ? where id = ?",
            Timestamp.from(lastLogin), userId(Persona.CASHIER_A1));

        JsonNode cashier = item(list(Persona.OWNER_A), Persona.CASHIER_A1);

        assertThat(cashier.get("phone").asString()).isEqualTo("+94771234567");
        assertThat(Instant.parse(cashier.get("lastLoginAt").asString())).isEqualTo(lastLogin);
    }

    @Test
    void managerSeesOnlyStaffTheyMayManage_SRS25() throws Exception {
        assertThat(emails(list(Persona.MANAGER_A1)))
            .containsExactlyInAnyOrderElementsOf(emailsOf(Persona.CASHIER_A1, Persona.TWO_TENANT_CASHIER));

        // A manager with all branches sees every CASHIER and KITCHEN_STAFF, including all-branches ones.
        createMember("cook.all@example.lk", tenantA, "KITCHEN_STAFF", true, "ACTIVE");
        Member allBranchesManager = createMember("manager.all@example.lk", tenantA, "MANAGER", true, "ACTIVE");
        String token = login(allBranchesManager.email()).accessToken();
        JsonNode page = JSON.readTree(mvc.perform(get(MEMBERS, tenantA).header("Authorization", "Bearer " + token))
            .andReturn().getResponse().getContentAsString());
        assertThat(emails(page)).containsExactlyInAnyOrder(Persona.CASHIER_A1.email, Persona.CASHIER_A2.email,
            Persona.TWO_TENANT_CASHIER.email, "cook.all@example.lk");
        assertThat(page.get("totalElements").asLong()).isEqualTo(4);
    }

    @Test
    void filtersByRoleStatusAndBranch() throws Exception {
        assertThat(emails(list(Persona.OWNER_A, "role", "CASHIER"))).containsExactlyInAnyOrderElementsOf(
            emailsOf(Persona.CASHIER_A1, Persona.CASHIER_A2, Persona.TWO_TENANT_CASHIER));
        assertThat(emails(list(Persona.OWNER_A, "role", " manager "))).containsExactlyInAnyOrderElementsOf(
            emailsOf(Persona.MANAGER_A1, Persona.INACTIVE_MEMBER_A));
        assertThat(emails(list(Persona.OWNER_A, "status", "INACTIVE"))).containsExactly(Persona.INACTIVE_MEMBER_A.email);
        assertThat(emails(list(Persona.OWNER_A, "status", "ACTIVE"))).hasSize(5);
        assertThat(emails(list(Persona.OWNER_A, "role", "MANAGER", "status", "ACTIVE")))
            .containsExactly(Persona.MANAGER_A1.email);

        // An all-branches member matches every branch filter.
        assertThat(emails(list(Persona.OWNER_A, "branchId", branchA2.toString()))).containsExactlyInAnyOrderElementsOf(
            emailsOf(Persona.OWNER_A, Persona.CASHIER_A2, Persona.INACTIVE_MEMBER_A));
        assertThat(emails(list(Persona.OWNER_A, "branchId", branchA1.toString()))).containsExactlyInAnyOrderElementsOf(
            emailsOf(Persona.OWNER_A, Persona.MANAGER_A1, Persona.CASHIER_A1, Persona.TWO_TENANT_CASHIER,
                Persona.INACTIVE_MEMBER_A));
        createMember("cashier.all@example.lk", tenantA, "CASHIER", true, "ACTIVE");
        assertThat(emails(list(Persona.OWNER_A, "role", "CASHIER", "branchId", branchA2.toString())))
            .containsExactlyInAnyOrder(Persona.CASHIER_A2.email, "cashier.all@example.lk");
        // Another tenant's or an unknown branch matches only all-branches members.
        assertThat(emails(list(Persona.OWNER_A, "role", "CASHIER", "branchId", branchB1.toString())))
            .containsExactly("cashier.all@example.lk");
    }

    @Test
    void otherTenantsMembersAreNeverListed_BR001() throws Exception {
        JsonNode page = list(Persona.OWNER_A);
        assertThat(emails(page)).doesNotContain(Persona.OWNER_B.email);
        assertThat(page.get("items").values()).extracting(item -> item.get("membershipId").asString())
            .doesNotContain(twoTenantCashierMembershipB.toString());
    }

    @Test
    void sortsByFullNameByDefaultWithTiesByMembershipId() throws Exception {
        // Every seeded user is "Nimal Perera": the tie-breaker alone decides.
        List<String> byId = TENANT_A.stream().map(p -> membershipId(p).toString()).sorted().toList();
        JsonNode page = list(Persona.OWNER_A);
        assertThat(page.get("items").values()).extracting(item -> item.get("membershipId").asString())
            .containsExactlyElementsOf(byId);

        rename(Persona.CASHIER_A2, "amal Bandara");
        rename(Persona.MANAGER_A1, "Zara Fernando");
        List<String> names = list(Persona.OWNER_A).get("items").values().stream()
            .map(item -> item.get("fullName").asString()).toList();
        assertThat(names.get(0)).isEqualTo("amal Bandara");   // ignoring case
        assertThat(names.get(names.size() - 1)).isEqualTo("Zara Fernando");
    }

    @Test
    void sortsByEveryWhitelistedField() throws Exception {
        token(Persona.OWNER_A);   // logs in now, before the last-login times below are set
        rename(Persona.OWNER_A, "Dilani");
        rename(Persona.MANAGER_A1, "Chamara");
        rename(Persona.CASHIER_A1, "Fathima");
        rename(Persona.CASHIER_A2, "Arjun");
        rename(Persona.TWO_TENANT_CASHIER, "Bhanuka");
        rename(Persona.INACTIVE_MEMBER_A, "Eranga");
        lastLogin(Persona.OWNER_A, "2026-11-20T10:00:00Z");
        lastLogin(Persona.MANAGER_A1, "2026-11-23T10:00:00Z");
        lastLogin(Persona.CASHIER_A1, "2026-11-21T10:00:00Z");
        lastLogin(Persona.CASHIER_A2, null);
        lastLogin(Persona.TWO_TENANT_CASHIER, "2026-11-22T10:00:00Z");
        lastLogin(Persona.INACTIVE_MEMBER_A, null);
        setMembershipRole(Persona.CASHIER_A2, "KITCHEN_STAFF");

        assertThat(names("fullName")).containsExactly("Arjun", "Bhanuka", "Chamara", "Dilani", "Eranga", "Fathima");
        assertThat(names("fullName,desc")).containsExactly("Fathima", "Eranga", "Dilani", "Chamara", "Bhanuka", "Arjun");
        assertThat(emails(list(Persona.OWNER_A, "sort", "email,asc"))).containsExactly(
            "cashier.a1@example.lk", "cashier.a2@example.lk", "cashier.ab@example.lk", "inactive.a@example.lk",
            "manager.a1@example.lk", "owner.a@example.lk");
        assertThat(emails(list(Persona.OWNER_A, "sort", "email,desc")).get(0)).isEqualTo("owner.a@example.lk");

        // Enums by name: CASHIER < KITCHEN_STAFF < MANAGER < OWNER; ties by membership id.
        List<String> roles = list(Persona.OWNER_A, "sort", "role").get("items").values().stream()
            .map(item -> item.get("role").asString()).toList();
        assertThat(roles).containsExactly("CASHIER", "CASHIER", "KITCHEN_STAFF", "MANAGER", "MANAGER", "OWNER");
        assertThat(names("role,desc").get(0)).isEqualTo("Dilani");
        assertThat(names("status,desc").get(0)).isEqualTo("Eranga");
        assertThat(names("status").get(5)).isEqualTo("Eranga");

        // Like PostgreSQL: no last login sorts last ascending and first descending.
        List<String> byLogin = names("lastLoginAt");
        assertThat(byLogin.subList(0, 4)).containsExactly("Dilani", "Fathima", "Bhanuka", "Chamara");
        assertThat(byLogin.subList(4, 6)).containsExactlyInAnyOrder("Arjun", "Eranga");
        List<String> byLoginDesc = names("lastLoginAt,desc");
        assertThat(byLoginDesc.subList(0, 2)).containsExactlyInAnyOrder("Arjun", "Eranga");
        assertThat(byLoginDesc.subList(2, 6)).containsExactly("Chamara", "Bhanuka", "Fathima", "Dilani");
    }

    @Test
    void pagesHaveStableBoundariesAndTotals_SRS52() throws Exception {
        List<String> all = emails(list(Persona.OWNER_A, "size", "100"));

        JsonNode first = list(Persona.OWNER_A, "size", "4");
        JsonNode second = list(Persona.OWNER_A, "size", "4", "page", "1");
        JsonNode beyond = list(Persona.OWNER_A, "size", "4", "page", "7");

        assertThat(emails(first)).containsExactlyElementsOf(all.subList(0, 4));
        assertThat(emails(second)).containsExactlyElementsOf(all.subList(4, 6));
        assertThat(emails(beyond)).isEmpty();
        for (JsonNode page : List.of(first, second, beyond)) {
            assertThat(page.get("totalElements").asLong()).isEqualTo(6);
            assertThat(page.get("totalPages").asInt()).isEqualTo(2);
            assertThat(page.get("size").asInt()).isEqualTo(4);
        }
        assertThat(beyond.get("page").asInt()).isEqualTo(7);

        JsonNode none = list(Persona.OWNER_A, "role", "KITCHEN_STAFF");
        assertThat(none.get("items").isEmpty()).isTrue();
        assertThat(none.get("totalElements").asLong()).isZero();
        assertThat(none.get("totalPages").asInt()).isZero();
    }

    @Test
    void invalidParametersAre400_SRS52() throws Exception {
        perform(Persona.OWNER_A, get(MEMBERS, tenantA)
                .param("role", "WAITER").param("status", "GONE").param("branchId", "A1")
                .param("page", "-1").param("size", "101").param("sort", "passwordHash"))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.role").exists())
            .andExpect(jsonPath("$.errors.status").exists())
            .andExpect(jsonPath("$.errors.branchId").exists())
            .andExpect(jsonPath("$.errors.page").exists())
            .andExpect(jsonPath("$.errors.size").exists())
            .andExpect(jsonPath("$.errors.sort").exists());
        for (String[] param : List.of(new String[] {"size", "0"}, new String[] {"page", "x"},
                new String[] {"sort", "fullName,up"}, new String[] {"sort", "id"}, new String[] {"sort", "email,asc,x"})) {
            perform(Persona.OWNER_A, get(MEMBERS, tenantA).param(param[0], param[1]))
                .andExpect(problem(400, "VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors." + param[0]).exists());
        }
    }

    @Test
    void noPasswordHashOrTokenIsEverListed_NFR008() throws Exception {
        String body = perform(Persona.OWNER_A, get(MEMBERS, tenantA)).andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain(passwordHash()).doesNotContainIgnoringCase("password")
            .doesNotContainIgnoringCase("hash").doesNotContainIgnoringCase("token");
    }

    /** NFR-011: the number of SQL statements does not depend on the number of members. */
    @Test
    void queryCountDoesNotGrowWithTheNumberOfMembers_NFR011() throws Exception {
        token(Persona.OWNER_A);
        list(Persona.OWNER_A);   // warm-up

        StatementCounter.reset();
        list(Persona.OWNER_A);
        int withSix = StatementCounter.count();

        for (int i = 0; i < 25; i++) {
            createMember("staff" + i + "@example.lk", tenantA, i % 2 == 0 ? "CASHIER" : "KITCHEN_STAFF", false, "ACTIVE",
                branchA1, branchA2);
        }
        StatementCounter.reset();
        JsonNode page = list(Persona.OWNER_A, "size", "100");
        int withThirtyOne = StatementCounter.count();

        assertThat(page.get("totalElements").asLong()).isEqualTo(31);
        assertThat(withThirtyOne).isEqualTo(withSix).isPositive().isLessThanOrEqualTo(8);
    }

    // ---------------------------------------------------------------- helpers

    private JsonNode item(JsonNode page, Persona persona) {
        return page.get("items").values().stream()
            .filter(item -> item.get("email").asString().equals(persona.email))
            .findFirst().orElseThrow(() -> new AssertionError(persona + " not listed"));
    }

    private List<String> names(String sort) throws Exception {
        return list(Persona.OWNER_A, "sort", sort).get("items").values().stream()
            .map(item -> item.get("fullName").asString()).toList();
    }

    private void rename(Persona persona, String fullName) {
        jdbc.update("update users set full_name = ? where id = ?", fullName, userId(persona));
    }

    private void lastLogin(Persona persona, String instant) {
        jdbc.update("update users set last_login_at = ? where id = ?",
            instant == null ? null : Timestamp.from(Instant.parse(instant)), userId(persona));
    }
}
