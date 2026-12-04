package lk.serveflow.tenancy.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.tenancy.internal.model.Branch;
import lk.serveflow.tenancy.internal.model.BranchMembership;
import lk.serveflow.tenancy.internal.model.BranchStatus;
import lk.serveflow.tenancy.internal.model.InvitationStatus;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.Restaurant;
import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.model.TenantMembership;
import lk.serveflow.tenancy.internal.model.UserInvitation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mapping of {@code user_invitations} against the Flyway schema (ddl-auto: validate), the jsonb
 * {@code branch_ids} round trip and the one-open-invitation index (BR-036, issue #31). Each test
 * makes at most one statement the database rejects (CONTRIBUTING.md, constraint tests).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class UserInvitationPersistenceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00.123456Z");

    @Autowired
    UserInvitationRepository invitations;

    @Autowired
    TenantRepository tenants;

    @Autowired
    RestaurantRepository restaurants;

    @Autowired
    BranchRepository branches;

    @Autowired
    TenantMembershipRepository memberships;

    @Autowired
    BranchMembershipRepository branchMemberships;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    Tenant tenant;
    Tenant otherTenant;
    UUID inviter;
    UUID b1;
    UUID b2;

    @BeforeEach
    void seed() {
        tenant = tenants.save(new Tenant("Tenant A", "tenant-a"));
        otherTenant = tenants.save(new Tenant("Tenant B", "tenant-b"));
        inviter = UUID.randomUUID();
        jdbc.update("insert into users (id, email, password_hash, full_name) values (?, 'inviter@example.lk', 'x', 'I')",
            inviter);
        Restaurant restaurant = restaurants.save(new Restaurant(tenant.getId(), "R"));
        b1 = branches.save(new Branch(tenant.getId(), restaurant.getId(), "B1", "B1", "Asia/Colombo")).getId();
        b2 = branches.save(new Branch(tenant.getId(), restaurant.getId(), "B2", "B2", "Asia/Colombo")).getId();
        em.flush();
    }

    private UserInvitation invitation(String email, String hash) {
        return new UserInvitation(tenant.getId(), email, MembershipRole.CASHIER, false, List.of(b1, b2), hash, inviter,
            NOW, NOW.plusSeconds(72 * 3600));
    }

    @Test
    void roundTripsEveryMappedFieldIncludingTheJsonbBranchList() {
        UserInvitation saved = invitations.save(invitation("Kamal@Example.lk", "h1"));
        em.flush();
        em.clear();

        UserInvitation reloaded = invitations.findByTenantIdAndId(tenant.getId(), saved.getId()).orElseThrow();
        assertThat(reloaded).isNotSameAs(saved).isEqualTo(saved);
        assertThat(reloaded.getEmail()).isEqualTo("kamal@example.lk");
        assertThat(reloaded.getRole()).isEqualTo(MembershipRole.CASHIER);
        assertThat(reloaded.isAllBranches()).isFalse();
        assertThat(reloaded.getBranchIds()).containsExactly(b1, b2);
        assertThat(reloaded.getTokenHash()).isEqualTo("h1");
        assertThat(reloaded.getInvitedBy()).isEqualTo(inviter);
        assertThat(reloaded.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(reloaded.getCreatedAt()).isEqualTo(NOW);
        assertThat(reloaded.getExpiresAt()).isEqualTo(NOW.plusSeconds(72 * 3600));
        assertThat(reloaded.getAcceptedAt()).isNull();
        assertThat(jdbc.queryForObject("select jsonb_typeof(branch_ids) from user_invitations where id = ?",
            String.class, saved.getId())).isEqualTo("array");
        assertThat(jdbc.queryForObject("select branch_ids @> ?::jsonb from user_invitations where id = ?",
            Boolean.class, "[\"" + b2 + "\"]", saved.getId())).isTrue();

        reloaded.accept(NOW.plusSeconds(5));
        em.flush();
        em.clear();
        UserInvitation accepted = invitations.findByTokenHash("h1").orElseThrow();
        assertThat(accepted.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);
        assertThat(accepted.getAcceptedAt()).isEqualTo(NOW.plusSeconds(5));
    }

    @Test
    void lockingFindersAreTenantAndStatusScoped() {
        UserInvitation pending = invitations.save(invitation("kamal@example.lk", "h1"));
        UserInvitation revoked = invitation("nimal@example.lk", "h2");
        revoked.setStatus(InvitationStatus.REVOKED);
        invitations.save(revoked);
        em.flush();

        assertThat(invitations.findPendingForUpdate(tenant.getId(), "kamal@example.lk")).contains(pending);
        assertThat(invitations.findPendingForUpdate(tenant.getId(), "nimal@example.lk")).isEmpty();
        assertThat(invitations.findPendingForUpdate(otherTenant.getId(), "kamal@example.lk")).isEmpty();
        assertThat(invitations.findForUpdateByTenantIdAndId(tenant.getId(), pending.getId())).contains(pending);
        assertThat(invitations.findForUpdateByTenantIdAndId(otherTenant.getId(), pending.getId())).isEmpty();
        assertThat(invitations.findByTenantIdAndId(otherTenant.getId(), pending.getId())).isEmpty();
        assertThat(invitations.findForUpdateByTokenHash("h2")).contains(revoked);
        assertThat(invitations.findForUpdateByTokenHash("unknown")).isEmpty();
    }

    @Test
    void rejectsASecondPendingInvitationForTheSameEmailIgnoringCase_BR036() {
        invitations.save(invitation("kamal@example.lk", "h1"));
        em.flush();

        assertThatThrownBy(() -> jdbc.update("""
                insert into user_invitations (tenant_id, email, role, token_hash, invited_by, expires_at)
                values (?, 'KAMAL@example.lk', 'CASHIER', 'h2', ?, now())""", tenant.getId(), inviter))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("uq_user_invitations_pending");
    }

    @Test
    void allowsNonPendingDuplicatesAndOtherTenants() {
        UserInvitation old = invitation("kamal@example.lk", "h1");
        old.setStatus(InvitationStatus.EXPIRED);
        invitations.save(old);
        invitations.save(invitation("kamal@example.lk", "h2"));
        invitations.save(new UserInvitation(otherTenant.getId(), "kamal@example.lk", MembershipRole.OWNER, true,
            List.of(), "h3", inviter, NOW, NOW.plusSeconds(60)));
        em.flush();

        assertThat(jdbc.queryForObject("select count(*) from user_invitations", Integer.class)).isEqualTo(3);
    }

    @Test
    void countsOnlyActiveBranchesOfTheTenant() {
        Branch inactive = branches.findByTenantIdAndId(tenant.getId(), b2).orElseThrow();
        inactive.setStatus(BranchStatus.INACTIVE);
        em.flush();

        assertThat(branches.countByTenantIdAndIdInAndStatus(tenant.getId(), List.of(b1, b2), BranchStatus.ACTIVE))
            .isEqualTo(1);
        assertThat(branches.countByTenantIdAndIdInAndStatus(otherTenant.getId(), List.of(b1), BranchStatus.ACTIVE))
            .isZero();
    }

    @Test
    void deletesOnlyTheMembershipsBranchAssignments() {
        UUID other = UUID.randomUUID();
        jdbc.update("insert into users (id, email, password_hash, full_name) values (?, 'o@example.lk', 'x', 'O')",
            other);
        TenantMembership membership = memberships.save(
            new TenantMembership(tenant.getId(), inviter, MembershipRole.CASHIER, false));
        TenantMembership keep = memberships.save(new TenantMembership(tenant.getId(), other, MembershipRole.CASHIER, false));
        branchMemberships.save(new BranchMembership(tenant.getId(), membership.getId(), b1));
        branchMemberships.save(new BranchMembership(tenant.getId(), membership.getId(), b2));
        branchMemberships.save(new BranchMembership(tenant.getId(), keep.getId(), b1));
        em.flush();

        assertThat(branchMemberships.deleteAllByTenantIdAndMembershipId(otherTenant.getId(), membership.getId())).isZero();
        assertThat(branchMemberships.deleteAllByTenantIdAndMembershipId(tenant.getId(), membership.getId())).isEqualTo(2);
        assertThat(branchMemberships.findBranchIds(tenant.getId(), keep.getId())).containsExactly(b1);
        assertThat(memberships.findByTenantIdAndId(tenant.getId(), membership.getId())).isPresent();
    }
}
