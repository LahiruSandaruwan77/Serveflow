package lk.serveflow.tenancy.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.temporal.ChronoUnit;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.tenancy.internal.model.Branch;
import lk.serveflow.tenancy.internal.model.BranchMembership;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.MembershipStatus;
import lk.serveflow.tenancy.internal.model.Restaurant;
import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.model.TenantMembership;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mapping of {@code tenant_memberships} and {@code branch_memberships} against the Flyway schema
 * (ddl-auto: validate), BR-003 uniqueness and the BR-004 owner rule.
 *
 * <p>Users belong to the identity module, so they are inserted with SQL rather than through
 * identity's internal repository. Each test makes at most one statement the database rejects.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class MembershipPersistenceTest {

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

    Tenant tenantA;
    Tenant tenantB;
    UUID userId;

    @BeforeEach
    void seed() {
        tenantA = tenants.save(new Tenant("Tenant A", "tenant-a"));
        tenantB = tenants.save(new Tenant("Tenant B", "tenant-b"));
        userId = insertUser("staff@example.lk");
    }

    @Test
    void tenantMembershipRoundTripsEveryMappedField() {
        TenantMembership membership = new TenantMembership(tenantA.getId(), userId, MembershipRole.CASHIER, false);
        membership.setStatus(MembershipStatus.INACTIVE);
        memberships.save(membership);
        em.flush();
        em.clear();

        TenantMembership reloaded = memberships.findByTenantIdAndId(tenantA.getId(), membership.getId()).orElseThrow();

        assertThat(reloaded).isNotSameAs(membership).isEqualTo(membership);
        assertThat(reloaded.getTenantId()).isEqualTo(tenantA.getId());
        assertThat(reloaded.getUserId()).isEqualTo(userId);
        assertThat(reloaded.getRole()).isEqualTo(MembershipRole.CASHIER);
        assertThat(reloaded.isAllBranches()).isFalse();
        assertThat(reloaded.getStatus()).isEqualTo(MembershipStatus.INACTIVE);
        assertThat(reloaded.getCreatedAt()).isCloseTo(membership.getCreatedAt(), within(1, ChronoUnit.MICROS));
        assertThat(reloaded.getUpdatedAt()).isCloseTo(membership.getUpdatedAt(), within(1, ChronoUnit.MICROS));
    }

    @Test
    void ownerMembershipsBuiltWithoutAllBranchesAreAcceptedByTheDatabase() {
        // The domain rule itself is unit-tested in model.TenantMembershipTest; this proves the
        // rows it produces satisfy ck_tenant_memberships_owner_all.
        TenantMembership owner = new TenantMembership(tenantA.getId(), userId, MembershipRole.OWNER, false);
        owner.setAllBranches(false);
        TenantMembership promoted = new TenantMembership(tenantB.getId(), userId, MembershipRole.MANAGER, false);
        promoted.setRole(MembershipRole.OWNER);

        memberships.saveAndFlush(owner);
        memberships.saveAndFlush(promoted);
        em.clear();

        assertThat(memberships.findByTenantIdAndId(tenantA.getId(), owner.getId()).orElseThrow().isAllBranches())
            .isTrue();
        assertThat(memberships.findByTenantIdAndId(tenantB.getId(), promoted.getId()).orElseThrow().isAllBranches())
            .isTrue();
    }

    @Test
    void findsMembershipsByTenantAndUser() {
        UUID otherUser = insertUser("other@example.lk");
        TenantMembership inA = memberships.save(new TenantMembership(tenantA.getId(), userId, MembershipRole.MANAGER, true));
        TenantMembership inB = memberships.save(new TenantMembership(tenantB.getId(), userId, MembershipRole.CASHIER, false));
        TenantMembership otherInA = memberships.save(
            new TenantMembership(tenantA.getId(), otherUser, MembershipRole.KITCHEN_STAFF, false));
        em.flush();
        em.clear();

        assertThat(memberships.findByTenantIdAndUserId(tenantA.getId(), userId)).contains(inA);
        assertThat(memberships.findByTenantIdAndUserId(tenantB.getId(), otherUser)).isEmpty();
        assertThat(memberships.findAllByUserId(userId)).containsExactlyInAnyOrder(inA, inB);
        assertThat(memberships.findAllByTenantId(tenantA.getId())).containsExactlyInAnyOrder(inA, otherInA);
        assertThat(memberships.findByTenantIdAndId(tenantB.getId(), inA.getId())).isEmpty();
    }

    @Test
    void duplicateTenantUserMembershipIsRejected() {
        memberships.saveAndFlush(new TenantMembership(tenantA.getId(), userId, MembershipRole.CASHIER, false));

        assertThatThrownBy(() -> memberships.saveAndFlush(
                new TenantMembership(tenantA.getId(), userId, MembershipRole.MANAGER, true)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void branchMembershipRoundTripsAndIsScopedToTheTenant() {
        Restaurant restaurant = restaurants.save(new Restaurant(tenantA.getId(), "Burger House"));
        Branch colombo = branches.save(new Branch(tenantA.getId(), restaurant.getId(), "Colombo", "CMB", "Asia/Colombo"));
        Branch kandy = branches.save(new Branch(tenantA.getId(), restaurant.getId(), "Kandy", "KDY", "Asia/Colombo"));
        TenantMembership cashier = memberships.save(
            new TenantMembership(tenantA.getId(), userId, MembershipRole.CASHIER, false));
        BranchMembership atColombo = branchMemberships.save(
            new BranchMembership(tenantA.getId(), cashier.getId(), colombo.getId()));
        BranchMembership atKandy = branchMemberships.save(
            new BranchMembership(tenantA.getId(), cashier.getId(), kandy.getId()));
        em.flush();
        em.clear();

        BranchMembership reloaded = branchMemberships.findByTenantIdAndId(tenantA.getId(), atColombo.getId())
            .orElseThrow();

        assertThat(reloaded).isNotSameAs(atColombo).isEqualTo(atColombo);
        assertThat(reloaded.getTenantId()).isEqualTo(tenantA.getId());
        assertThat(reloaded.getMembershipId()).isEqualTo(cashier.getId());
        assertThat(reloaded.getBranchId()).isEqualTo(colombo.getId());
        assertThat(branchMemberships.findAllByTenantIdAndMembershipId(tenantA.getId(), cashier.getId()))
            .containsExactlyInAnyOrder(atColombo, atKandy);
        assertThat(branchMemberships.findByTenantIdAndId(tenantB.getId(), atColombo.getId())).isEmpty();
        assertThat(branchMemberships.findAllByTenantIdAndMembershipId(tenantB.getId(), cashier.getId())).isEmpty();
    }

    private UUID insertUser(String email) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name) VALUES (?, ?, 'x', 'Staff')", id, email);
        return id;
    }
}
