package lk.serveflow.tenancy.internal.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.EntityManager;
import lk.serveflow.TestcontainersConfiguration;
import lk.serveflow.tenancy.internal.model.Branch;
import lk.serveflow.tenancy.internal.model.BranchStatus;
import lk.serveflow.tenancy.internal.model.Restaurant;
import lk.serveflow.tenancy.internal.model.RestaurantStatus;
import lk.serveflow.tenancy.internal.model.Tenant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mapping of {@code restaurants} and {@code branches} against the Flyway schema
 * (ddl-auto: validate), and tenant scoping of their repositories (BR-001).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class RestaurantBranchPersistenceTest {

    @Autowired
    TenantRepository tenants;

    @Autowired
    RestaurantRepository restaurants;

    @Autowired
    BranchRepository branches;

    @Autowired
    EntityManager em;

    Tenant tenantA;
    Tenant tenantB;

    @BeforeEach
    void seed() {
        tenantA = tenants.save(new Tenant("Tenant A", "tenant-a"));
        tenantB = tenants.save(new Tenant("Tenant B", "tenant-b"));
    }

    @Test
    void restaurantRoundTripsEveryMappedField() {
        Restaurant restaurant = new Restaurant(tenantA.getId(), "Burger House");
        restaurant.setDescription("Smash burgers and kottu");
        restaurant.setLogoUrl("https://cdn.example.lk/logo.png");
        restaurant.setStatus(RestaurantStatus.INACTIVE);
        restaurants.save(restaurant);
        em.flush();
        em.clear();

        Restaurant reloaded = restaurants.findByTenantIdAndId(tenantA.getId(), restaurant.getId()).orElseThrow();

        assertThat(reloaded).isNotSameAs(restaurant).isEqualTo(restaurant);
        assertThat(reloaded.getTenantId()).isEqualTo(tenantA.getId());
        assertThat(reloaded.getName()).isEqualTo("Burger House");
        assertThat(reloaded.getDescription()).isEqualTo("Smash burgers and kottu");
        assertThat(reloaded.getLogoUrl()).isEqualTo("https://cdn.example.lk/logo.png");
        assertThat(reloaded.getStatus()).isEqualTo(RestaurantStatus.INACTIVE);
        assertThat(reloaded.getCreatedAt()).isCloseTo(restaurant.getCreatedAt(), within(1, ChronoUnit.MICROS));
        assertThat(reloaded.getUpdatedAt()).isCloseTo(restaurant.getUpdatedAt(), within(1, ChronoUnit.MICROS));
    }

    @Test
    void branchRoundTripsEveryMappedField() {
        Restaurant restaurant = restaurants.save(new Restaurant(tenantA.getId(), "Burger House"));
        // lower-case input: the normalised code must satisfy ck_branches_code
        Branch branch = new Branch(tenantA.getId(), restaurant.getId(), "Colombo 03", " cmb-03 ", "Asia/Colombo");
        branch.setAddress("12 Galle Road, Colombo 03");
        branch.setPhone("+94112345678");
        branch.setEmail("  Colombo@BurgerHouse.LK ");
        branch.setServiceChargeRate(new BigDecimal("0.1000"));
        branch.setTaxRate(new BigDecimal("0.0825"));
        branch.setQrOrderingEnabled(false);
        branch.setQrAutoAccept(true);
        branch.setStatus(BranchStatus.INACTIVE);
        branches.save(branch);
        em.flush();
        em.clear();

        Branch reloaded = branches.findByTenantIdAndId(tenantA.getId(), branch.getId()).orElseThrow();

        assertThat(reloaded).isNotSameAs(branch).isEqualTo(branch);
        assertThat(reloaded.getTenantId()).isEqualTo(tenantA.getId());
        assertThat(reloaded.getRestaurantId()).isEqualTo(restaurant.getId());
        assertThat(reloaded.getName()).isEqualTo("Colombo 03");
        assertThat(reloaded.getCode()).isEqualTo("CMB-03");
        assertThat(reloaded.getAddress()).isEqualTo("12 Galle Road, Colombo 03");
        assertThat(reloaded.getPhone()).isEqualTo("+94112345678");
        assertThat(reloaded.getEmail()).isEqualTo("colombo@burgerhouse.lk");
        assertThat(reloaded.getTimezone()).isEqualTo("Asia/Colombo");
        // BigDecimal.equals compares scale too: NUMERIC(5,4) must come back with scale 4
        assertThat(reloaded.getServiceChargeRate()).isEqualTo(new BigDecimal("0.1000"));
        assertThat(reloaded.getTaxRate()).isEqualTo(new BigDecimal("0.0825"));
        assertThat(reloaded.isQrOrderingEnabled()).isFalse();
        assertThat(reloaded.isQrAutoAccept()).isTrue();
        assertThat(reloaded.getStatus()).isEqualTo(BranchStatus.INACTIVE);
        assertThat(reloaded.getCreatedAt()).isCloseTo(branch.getCreatedAt(), within(1, ChronoUnit.MICROS));
        assertThat(reloaded.getUpdatedAt()).isCloseTo(branch.getUpdatedAt(), within(1, ChronoUnit.MICROS));
    }

    @Test
    void newBranchGetsSchemaDefaults() {
        Restaurant restaurant = restaurants.save(new Restaurant(tenantA.getId(), "Burger House"));
        Branch branch = branches.save(new Branch(tenantA.getId(), restaurant.getId(), "Kandy", "KDY", "Asia/Colombo"));
        em.flush();
        em.clear();

        Branch reloaded = branches.findByTenantIdAndId(tenantA.getId(), branch.getId()).orElseThrow();

        assertThat(reloaded.getServiceChargeRate()).isEqualTo(new BigDecimal("0.0000"));
        assertThat(reloaded.getTaxRate()).isEqualTo(new BigDecimal("0.0000"));
        assertThat(reloaded.isQrOrderingEnabled()).isTrue();
        assertThat(reloaded.isQrAutoAccept()).isFalse();
        assertThat(reloaded.getStatus()).isEqualTo(BranchStatus.ACTIVE);
        assertThat(reloaded.getEmail()).isNull();
    }

    @Test
    void lookupsAreScopedToTheTenant() {
        Restaurant restaurantA = restaurants.save(new Restaurant(tenantA.getId(), "A Restaurant"));
        Restaurant otherRestaurantA = restaurants.save(new Restaurant(tenantA.getId(), "A Second Restaurant"));
        Restaurant restaurantB = restaurants.save(new Restaurant(tenantB.getId(), "B Restaurant"));
        Branch branchA = branches.save(new Branch(tenantA.getId(), restaurantA.getId(), "A1", "A1", "Asia/Colombo"));
        Branch otherBranchA = branches.save(
            new Branch(tenantA.getId(), otherRestaurantA.getId(), "A2", "A2", "Asia/Colombo"));
        Branch branchB = branches.save(new Branch(tenantB.getId(), restaurantB.getId(), "B1", "B1", "Asia/Colombo"));
        em.flush();
        em.clear();

        assertThat(restaurants.findByTenantIdAndId(tenantA.getId(), restaurantB.getId())).isEmpty();
        assertThat(restaurants.findAllByTenantId(tenantA.getId()))
            .containsExactlyInAnyOrder(restaurantA, otherRestaurantA);

        assertThat(branches.findByTenantIdAndId(tenantA.getId(), branchB.getId())).isEmpty();
        assertThat(branches.findAllByTenantId(tenantA.getId())).containsExactlyInAnyOrder(branchA, otherBranchA);
        assertThat(branches.findAllByTenantIdAndRestaurantId(tenantA.getId(), restaurantA.getId()))
            .containsExactly(branchA);
        assertThat(branches.findAllByTenantIdAndRestaurantId(tenantA.getId(), restaurantB.getId())).isEmpty();
    }

    /** The projection behind {@code TenantAccess#requireBranchRef}: restaurant and status, tenant-scoped. */
    @Test
    void findScopeReturnsRestaurantAndStatusWithinTheTenantOnly() {
        Restaurant restaurantA = restaurants.save(new Restaurant(tenantA.getId(), "A Restaurant"));
        Branch branchA = branches.save(new Branch(tenantA.getId(), restaurantA.getId(), "A1", "A1", "Asia/Colombo"));
        branchA.setStatus(BranchStatus.INACTIVE);
        em.flush();
        em.clear();

        assertThat(branches.findScope(tenantA.getId(), branchA.getId()))
            .contains(new BranchScope(branchA.getId(), restaurantA.getId(), BranchStatus.INACTIVE));
        assertThat(branches.findScope(tenantB.getId(), branchA.getId())).isEmpty();
    }
}
