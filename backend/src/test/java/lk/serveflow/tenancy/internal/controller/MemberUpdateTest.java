package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

/**
 * {@code PATCH /api/v1/tenants/{tenantId}/members/{membershipId}} (FR-016–FR-019, FR-068, BR-003,
 * BR-004, SRS 2.5, issue #32): scope, self, branch rules, status and audit. The last-owner rule is in
 * {@link MemberLastOwnerTest}.
 */
class MemberUpdateTest extends MemberTestSupport {

    private static final String TENANT = "/api/v1/tenants/{tenantId}";

    // ----------------------------------------------------------------- scope

    @Test
    void managerManagesTheCashierOfTheirBranch_SRS25() throws Exception {
        JsonNode member = updated(Persona.MANAGER_A1, membershipId(Persona.CASHIER_A1), body("role", "KITCHEN_STAFF"));

        assertThat(member.get("role").asString()).isEqualTo("KITCHEN_STAFF");
        assertThat(membershipRow(membershipId(Persona.CASHIER_A1))).containsEntry("role", "KITCHEN_STAFF");
        assertThat(auditRow(ROLE_CHANGED)).containsEntry("actor_user_id", userId(Persona.MANAGER_A1));
    }

    @Test
    void managerCannotTouchMembersOutsideTheirScope_SRS25() throws Exception {
        Member otherManager = createMember("manager.two@example.lk", tenantA, "MANAGER", false, "ACTIVE", branchA1);
        Member allBranchesCashier = createMember("cashier.all@example.lk", tenantA, "CASHIER", true, "ACTIVE");

        for (UUID target : List.of(membershipId(Persona.CASHIER_A2), otherManager.membershipId(),
                membershipId(Persona.OWNER_A), allBranchesCashier.membershipId())) {
            update(Persona.MANAGER_A1, target, body("status", "INACTIVE")).andExpect(problem(403, MEMBER_OUT_OF_SCOPE));
        }
        assertThat(membershipAuditCount()).isZero();
        assertThat(membershipRow(membershipId(Persona.CASHIER_A2))).containsEntry("status", "ACTIVE");
    }

    @Test
    void managerCannotPromoteOrReachBeyondTheirBranches_SRS25() throws Exception {
        UUID cashier = membershipId(Persona.CASHIER_A1);
        update(Persona.MANAGER_A1, cashier, body("role", "MANAGER")).andExpect(problem(403, ROLE_NOT_ALLOWED));
        update(Persona.MANAGER_A1, cashier, body("role", "OWNER")).andExpect(problem(403, ROLE_NOT_ALLOWED));
        update(Persona.MANAGER_A1, cashier, body("branchIds", List.of(branchA2)))
            .andExpect(problem(403, BRANCH_FORBIDDEN));
        update(Persona.MANAGER_A1, cashier, body("branchIds", List.of(branchA1, branchA2)))
            .andExpect(problem(403, BRANCH_FORBIDDEN));
        update(Persona.MANAGER_A1, cashier, body("allBranches", true)).andExpect(problem(403, BRANCH_FORBIDDEN));

        assertThat(membershipRow(cashier)).containsEntry("role", "CASHIER").containsEntry("all_branches", false);
        assertThat(branchIdsOf(cashier)).containsExactly(branchA1);
        assertThat(membershipAuditCount()).isZero();
    }

    @Test
    void ownerManagesEveryone_SRS25() throws Exception {
        Member secondOwner = createMember("owner.two@example.lk", tenantA, "OWNER", true, "ACTIVE");

        updated(Persona.OWNER_A, membershipId(Persona.MANAGER_A1), body("allBranches", true));
        updated(Persona.OWNER_A, membershipId(Persona.CASHIER_A2), body("role", "MANAGER"));
        updated(Persona.OWNER_A, secondOwner.membershipId(), body("status", "INACTIVE"));

        assertThat(membershipRow(membershipId(Persona.MANAGER_A1))).containsEntry("all_branches", true);
        assertThat(branchIdsOf(membershipId(Persona.MANAGER_A1))).isEmpty();
        assertThat(membershipRow(membershipId(Persona.CASHIER_A2))).containsEntry("role", "MANAGER");
        assertThat(membershipRow(secondOwner.membershipId())).containsEntry("status", "INACTIVE");
    }

    // ------------------------------------------------------------------ self

    @Test
    void nobodyChangesTheirOwnMembership_FR018() throws Exception {
        update(Persona.OWNER_A, membershipId(Persona.OWNER_A), body("role", "MANAGER", "allBranches", true))
            .andExpect(problem(403, CANNOT_MODIFY_SELF));
        update(Persona.OWNER_A, membershipId(Persona.OWNER_A), body("status", "INACTIVE"))
            .andExpect(problem(403, CANNOT_MODIFY_SELF));
        update(Persona.MANAGER_A1, membershipId(Persona.MANAGER_A1), body("status", "INACTIVE"))
            .andExpect(problem(403, CANNOT_MODIFY_SELF));
        update(Persona.MANAGER_A1, membershipId(Persona.MANAGER_A1), body("role", "CASHIER"))
            .andExpect(problem(403, CANNOT_MODIFY_SELF));

        assertThat(membershipRow(membershipId(Persona.OWNER_A))).containsEntry("role", "OWNER").containsEntry("status", "ACTIVE");
        assertThat(membershipRow(membershipId(Persona.MANAGER_A1))).containsEntry("role", "MANAGER").containsEntry("status", "ACTIVE");
        assertThat(membershipAuditCount()).isZero();
    }

    // ------------------------------------------------------------- branches

    @Test
    void promotingToOwnerForcesAllBranches_BR004() throws Exception {
        UUID cashier = membershipId(Persona.CASHIER_A1);

        JsonNode member = updated(Persona.OWNER_A, cashier,
            body("role", "OWNER", "allBranches", false, "branchIds", List.of(branchA2)));

        assertThat(member.get("role").asString()).isEqualTo("OWNER");
        assertThat(member.get("allBranches").asBoolean()).isTrue();
        assertThat(member.get("branchIds").isEmpty()).isTrue();
        assertThat(membershipRow(cashier)).containsEntry("role", "OWNER").containsEntry("all_branches", true);
        assertThat(branchIdsOf(cashier)).isEmpty();
        assertThat(auditCount(ROLE_CHANGED)).isEqualTo(1);
        assertThat(auditCount(BRANCHES_CHANGED)).isEqualTo(1);   // allBranches flipped
    }

    @Test
    void anOwnerLeavingTheRoleNeedsBranches_BR004() throws Exception {
        Member secondOwner = createMember("owner.two@example.lk", tenantA, "OWNER", true, "ACTIVE");
        UUID target = secondOwner.membershipId();

        update(Persona.OWNER_A, target, body("role", "CASHIER")).andExpect(problem(422, BRANCH_ASSIGNMENT_REQUIRED));
        update(Persona.OWNER_A, target, body("role", "CASHIER", "allBranches", false))
            .andExpect(problem(422, BRANCH_ASSIGNMENT_REQUIRED));
        update(Persona.OWNER_A, target, body("role", "CASHIER", "branchIds", List.of()))
            .andExpect(problem(422, BRANCH_ASSIGNMENT_REQUIRED));
        assertThat(membershipRow(target)).containsEntry("role", "OWNER");
        assertThat(membershipAuditCount()).isZero();

        JsonNode member = updated(Persona.OWNER_A, target, body("role", "CASHIER", "branchIds", List.of(branchA2)));

        assertThat(member.get("allBranches").asBoolean()).isFalse();
        assertThat(member.get("branchIds").values()).extracting(JsonNode::asString).containsExactly(branchA2.toString());
        assertThat(membershipRow(target)).containsEntry("role", "CASHIER").containsEntry("all_branches", false);
        assertThat(branchIdsOf(target)).containsExactly(branchA2);
    }

    @Test
    void anOwnerMayBecomeAnAllBranchesManager() throws Exception {
        Member secondOwner = createMember("owner.two@example.lk", tenantA, "OWNER", true, "ACTIVE");

        JsonNode member = updated(Persona.OWNER_A, secondOwner.membershipId(), body("role", "MANAGER", "allBranches", true));

        assertThat(member.get("allBranches").asBoolean()).isTrue();
        assertThat(auditCount(ROLE_CHANGED)).isEqualTo(1);
        assertThat(auditCount(BRANCHES_CHANGED)).isZero();   // all branches before and after
    }

    @Test
    void turningAllBranchesOffNeedsBranches_FR017() throws Exception {
        UUID manager = createMember("manager.all@example.lk", tenantA, "MANAGER", true, "ACTIVE").membershipId();

        update(Persona.OWNER_A, manager, body("allBranches", false)).andExpect(problem(422, BRANCH_ASSIGNMENT_REQUIRED));
        assertThat(membershipRow(manager)).containsEntry("all_branches", true);

        // branchIds is ignored while allBranches stays true.
        JsonNode unchanged = updated(Persona.OWNER_A, manager, body("branchIds", List.of(branchA1)));
        assertThat(unchanged.get("allBranches").asBoolean()).isTrue();
        assertThat(membershipAuditCount()).isZero();

        updated(Persona.OWNER_A, manager, body("allBranches", false, "branchIds", List.of(branchA1)));
        assertThat(membershipRow(manager)).containsEntry("all_branches", false);
        assertThat(branchIdsOf(manager)).containsExactly(branchA1);
    }

    @Test
    void unknownInactiveOrForeignBranchesAre422_FR007() throws Exception {
        UUID inactive = insertBranch(tenantA, restaurantA, "A3 Galle", "A3");
        setBranchStatus(inactive, "INACTIVE");
        UUID cashier = membershipId(Persona.CASHIER_A1);

        for (UUID branch : List.of(branchB1, inactive, UUID.randomUUID())) {
            update(Persona.OWNER_A, cashier, body("branchIds", List.of(branchA1, branch)))
                .andExpect(problem(422, "BRANCH_NOT_FOUND"));
        }
        // Existence is checked before access: a manager naming another tenant's branch also gets 422.
        update(Persona.MANAGER_A1, cashier, body("branchIds", List.of(branchB1))).andExpect(problem(422, "BRANCH_NOT_FOUND"));
        assertThat(branchIdsOf(cashier)).containsExactly(branchA1);
        assertThat(membershipAuditCount()).isZero();
    }

    @Test
    void emptyOrDuplicateBranchListsAreRejected() throws Exception {
        UUID cashier = membershipId(Persona.CASHIER_A1);
        update(Persona.OWNER_A, cashier, body("branchIds", List.of())).andExpect(problem(422, BRANCH_ASSIGNMENT_REQUIRED));
        update(Persona.OWNER_A, cashier, body("branchIds", List.of(branchA1, branchA1)))
            .andExpect(problem(400, "VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.branchIds").value("must not contain duplicates"));
        assertThat(branchIdsOf(cashier)).containsExactly(branchA1);
    }

    @Test
    void theBranchSetIsReplacedNotMerged_FR017() throws Exception {
        UUID cashier = membershipId(Persona.CASHIER_A1);
        List<UUID> originalRows = branchMembershipRowIds(cashier);

        JsonNode member = updated(Persona.OWNER_A, cashier, body("branchIds", List.of(branchA2)));
        assertThat(member.get("branchIds").values()).extracting(JsonNode::asString).containsExactly(branchA2.toString());
        assertThat(branchIdsOf(cashier)).containsExactly(branchA2);
        assertThat(branchMembershipRowIds(cashier)).doesNotContainAnyElementsOf(originalRows);

        updated(Persona.OWNER_A, cashier, body("branchIds", List.of(branchA2, branchA1)));
        assertThat(branchIdsOf(cashier)).containsExactlyInAnyOrder(branchA1, branchA2);

        JsonNode details = JSON.readTree(jdbc.queryForObject(
            "select details::text from audit_logs where action = ? and details -> 'newBranchIds' = cast(? as jsonb)",
            String.class, BRANCHES_CHANGED, "[\"" + branchA2 + "\"]"));
        assertThat(details.get("oldBranchIds").values()).extracting(JsonNode::asString).containsExactly(branchA1.toString());
        assertThat(details.get("newBranchIds").values()).extracting(JsonNode::asString).containsExactly(branchA2.toString());
        assertThat(details.get("oldAllBranches").asBoolean()).isFalse();
        assertThat(details.get("newAllBranches").asBoolean()).isFalse();
        assertThat(auditCount(BRANCHES_CHANGED)).isEqualTo(2);
    }

    // ------------------------------------------------------- no-op, body

    @Test
    void aRequestThatChangesNothingWritesNoAuditEntry_SRS52() throws Exception {
        UUID cashier = membershipId(Persona.CASHIER_A1);
        List<UUID> rows = branchMembershipRowIds(cashier);

        JsonNode member = updated(Persona.OWNER_A, cashier,
            body("role", "CASHIER", "allBranches", false, "branchIds", List.of(branchA1), "status", "ACTIVE"));
        updated(Persona.OWNER_A, cashier, body());

        assertThat(member.get("membershipId").asString()).isEqualTo(cashier.toString());
        assertThat(member.get("role").asString()).isEqualTo("CASHIER");
        assertThat(membershipAuditCount()).isZero();
        assertThat(branchMembershipRowIds(cashier)).isEqualTo(rows);   // not even rewritten
    }

    @Test
    void invalidBodiesAre400() throws Exception {
        UUID cashier = membershipId(Persona.CASHIER_A1);
        Map<String, Object> unknownField = body("status", "INACTIVE", "tenantId", tenantB);
        update(Persona.OWNER_A, cashier, unknownField)
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.tenantId").exists());
        update(Persona.OWNER_A, cashier, body("role", "WAITER"))
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.role").exists());
        update(Persona.OWNER_A, cashier, body("status", "DELETED"))
            .andExpect(problem(400, "VALIDATION_FAILED")).andExpect(jsonPath("$.errors.status").exists());
        for (String field : List.of("role", "allBranches", "branchIds", "status")) {
            update(Persona.OWNER_A, cashier, body(field, null)).andExpect(problem(400, "VALIDATION_FAILED"));
        }
        update(Persona.OWNER_A, cashier, body("branchIds", List.of("nope"))).andExpect(problem(400, "VALIDATION_FAILED"));
        perform(Persona.OWNER_A, patch(MEMBER, tenantA, cashier).contentType(MediaType.APPLICATION_JSON).content("{"))
            .andExpect(problem(400, "MALFORMED_REQUEST"));

        assertThat(membershipRow(cashier)).containsEntry("status", "ACTIVE").containsEntry("role", "CASHIER");
        assertThat(membershipAuditCount()).isZero();
    }

    // ---------------------------------------------------------------- status

    @Test
    void deactivationAppliesOnTheNextRequestAndOnlyInThisTenant_FR008_FR019() throws Exception {
        String accessToken = token(Persona.TWO_TENANT_CASHIER);
        mvc.perform(get(TENANT, tenantA).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isOk());

        JsonNode member = updated(Persona.OWNER_A, membershipId(Persona.TWO_TENANT_CASHIER), body("status", "INACTIVE"));

        assertThat(member.get("status").asString()).isEqualTo("INACTIVE");
        mvc.perform(get(TENANT, tenantA).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(problem(403, MEMBERSHIP_INACTIVE));
        mvc.perform(get(TENANT, tenantB).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isOk());
        assertThat(membershipRow(twoTenantCashierMembershipB)).containsEntry("status", "ACTIVE");
        // Sessions are not revoked: the same access token still works elsewhere.
        assertThat(count("select count(*) from refresh_tokens where user_id = ? and revoked_at is null",
            userId(Persona.TWO_TENANT_CASHIER))).isEqualTo(1);

        JsonNode details = auditDetails(DEACTIVATED);
        assertThat(details.get("oldStatus").asString()).isEqualTo("ACTIVE");
        assertThat(details.get("newStatus").asString()).isEqualTo("INACTIVE");

        // Reactivation restores access.
        JsonNode reactivated = updated(Persona.OWNER_A, membershipId(Persona.TWO_TENANT_CASHIER), body("status", "ACTIVE"));
        assertThat(reactivated.get("status").asString()).isEqualTo("ACTIVE");
        mvc.perform(get(TENANT, tenantA).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isOk());
        assertThat(auditCount(ACTIVATED)).isEqualTo(1);
        assertThat(auditDetails(ACTIVATED).get("newStatus").asString()).isEqualTo("ACTIVE");
    }

    @Test
    void anInactiveMembershipCanBeChangedAndReactivated() throws Exception {
        UUID inactive = membershipId(Persona.INACTIVE_MEMBER_A);

        JsonNode member = updated(Persona.OWNER_A, inactive, body("role", "CASHIER", "status", "ACTIVE"));

        assertThat(member.get("status").asString()).isEqualTo("ACTIVE");
        assertThat(member.get("role").asString()).isEqualTo("CASHIER");
        assertThat(auditCount(ROLE_CHANGED)).isEqualTo(1);
        assertThat(auditCount(ACTIVATED)).isEqualTo(1);
    }

    @Test
    void reactivatingAMemberWhoseAccountIsInactiveIs409_FR008() throws Exception {
        UUID cashier = membershipId(Persona.CASHIER_A2);
        updated(Persona.OWNER_A, cashier, body("status", "INACTIVE"));
        setUserStatus(userId(Persona.CASHIER_A2), "INACTIVE");

        update(Persona.OWNER_A, cashier, body("status", "ACTIVE")).andExpect(problem(409, "USER_ACCOUNT_INACTIVE"));

        assertThat(membershipRow(cashier)).containsEntry("status", "INACTIVE");
        assertThat(auditCount(ACTIVATED)).isZero();
        // Other changes to the inactive member are still allowed.
        updated(Persona.OWNER_A, cashier, body("role", "KITCHEN_STAFF"));
    }

    // ----------------------------------------------------------------- audit

    @Test
    void everyKindOfChangeIsAuditedOnce_FR068() throws Exception {
        UUID cashier = membershipId(Persona.CASHIER_A1);

        JsonNode member = updated(Persona.OWNER_A, cashier,
            body("role", "KITCHEN_STAFF", "branchIds", List.of(branchA2), "status", "INACTIVE"));

        assertThat(member.propertyNames()).containsExactlyInAnyOrder("membershipId", "userId", "fullName", "email",
            "phone", "role", "allBranches", "branchIds", "status", "lastLoginAt");
        for (String action : List.of(ROLE_CHANGED, BRANCHES_CHANGED, DEACTIVATED)) {
            assertThat(auditRow(action)).as(action)
                .containsEntry("tenant_id", tenantA)
                .containsEntry("actor_user_id", userId(Persona.OWNER_A))
                .containsEntry("entity_type", "MEMBERSHIP")
                .containsEntry("entity_id", cashier);
            JsonNode details = auditDetails(action);
            assertThat(details.get("membershipId").asString()).isEqualTo(cashier.toString());
            assertThat(details.get("userId").asString()).isEqualTo(userId(Persona.CASHIER_A1).toString());
        }
        assertThat(auditDetails(ROLE_CHANGED).get("oldRole").asString()).isEqualTo("CASHIER");
        assertThat(auditDetails(ROLE_CHANGED).get("newRole").asString()).isEqualTo("KITCHEN_STAFF");
        assertThat(auditCount(ACTIVATED)).isZero();

        String audits = String.join(" ", jdbc.queryForList("select details::text from audit_logs", String.class));
        assertThat(audits).doesNotContain(passwordHash()).doesNotContain("password").doesNotContain("token");
    }
}
