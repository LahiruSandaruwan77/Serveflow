package lk.serveflow.tenancy.internal.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Tenant isolation for every staff-member endpoint (BR-001, FR-005–FR-008, NFR-005, SRS 2.5, issue #32):
 * no token, another tenant, another tenant's membership id, staff roles, a suspended tenant and an
 * inactive caller. None of the refused requests changes anything.
 */
class MemberIsolationTest extends MemberTestSupport {

    /** Every refused request leaves the data as seeded: no audit entry, no reset link. */
    @AfterEach
    void nothingChanged() {
        assertThat(membershipAuditCount()).isZero();
        assertThat(auditCount(RESET_ISSUED)).isZero();
        assertThat(count("select count(*) from password_reset_tokens")).isZero();
        assertThat(membershipRow(membershipId(Persona.CASHIER_A2))).containsEntry("role", "CASHIER")
            .containsEntry("status", "ACTIVE");
    }

    @Test
    void everyEndpointNeedsAToken() throws Exception {
        UUID target = membershipId(Persona.CASHIER_A2);
        assertNoTokenGets401(tenant -> get(MEMBERS, tenant));
        assertNoTokenGets401(tenant -> json(patch(MEMBER, tenant, target), body("status", "INACTIVE")));
        assertNoTokenGets401(tenant -> post(RESET, tenant, target));
    }

    @Test
    void anotherTenantGets404OnEveryEndpoint_BR001() throws Exception {
        UUID target = membershipId(Persona.CASHIER_A2);
        assertOtherTenantGets404(tenant -> get(MEMBERS, tenant));
        assertOtherTenantGets404(tenant -> json(patch(MEMBER, tenant, target), body("status", "INACTIVE")));
        assertOtherTenantGets404(tenant -> post(RESET, tenant, target));
    }

    @Test
    void anotherTenantsMembershipIdIs404InTheirOwnTenant_FR007() throws Exception {
        UUID target = membershipId(Persona.CASHIER_A2);
        performJson(Persona.OWNER_B, patch(MEMBER, tenantB, target), body("status", "INACTIVE"))
            .andExpect(problem(404, MEMBER_NOT_FOUND));
        perform(Persona.OWNER_B, post(RESET, tenantB, target)).andExpect(problem(404, MEMBER_NOT_FOUND));

        // Unknown and malformed ids look the same.
        update(Persona.OWNER_A, UUID.randomUUID(), body("status", "INACTIVE")).andExpect(problem(404, MEMBER_NOT_FOUND));
        performJson(Persona.OWNER_A, patch(MEMBER, tenantA, "not-a-uuid"), body("status", "INACTIVE"))
            .andExpect(problem(404, MEMBER_NOT_FOUND));
        reset(Persona.OWNER_A, UUID.randomUUID()).andExpect(problem(404, MEMBER_NOT_FOUND));
        perform(Persona.OWNER_A, post(RESET, tenantA, "not-a-uuid")).andExpect(problem(404, MEMBER_NOT_FOUND));
    }

    @Test
    void cashierAndKitchenStaffGet403OnEveryEndpoint_SRS25() throws Exception {
        UUID target = membershipId(Persona.CASHIER_A2);
        assertCashierAndKitchenStaffGet403(tenant -> get(MEMBERS, tenant));
        assertCashierAndKitchenStaffGet403(tenant -> json(patch(MEMBER, tenant, target), body("status", "INACTIVE")));
        assertCashierAndKitchenStaffGet403(tenant -> post(RESET, tenant, target));
    }

    @Test
    void suspendedTenantGets403OnEveryEndpoint_BR031() throws Exception {
        UUID unknown = UUID.randomUUID();
        assertSuspendedTenantGets403(tenant -> get(MEMBERS, tenant));
        assertSuspendedTenantGets403(tenant -> json(patch(MEMBER, tenant, unknown), body("status", "INACTIVE")));
        assertSuspendedTenantGets403(tenant -> post(RESET, tenant, unknown));
    }

    @Test
    void inactiveMembershipGets403OnEveryEndpoint_FR008() throws Exception {
        UUID target = membershipId(Persona.CASHIER_A2);
        assertInactiveMembershipGets403(tenant -> get(MEMBERS, tenant));
        assertInactiveMembershipGets403(tenant -> json(patch(MEMBER, tenant, target), body("status", "INACTIVE")));
        assertInactiveMembershipGets403(tenant -> post(RESET, tenant, target));
    }
}
