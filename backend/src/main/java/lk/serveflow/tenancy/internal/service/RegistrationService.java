package lk.serveflow.tenancy.internal.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.InetAddress;
import java.util.Map;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.identity.api.EmailTakenException;
import lk.serveflow.identity.api.NewUser;
import lk.serveflow.identity.api.UserAccounts;
import lk.serveflow.identity.api.UserSummary;
import lk.serveflow.tenancy.internal.dto.RegisterBusinessRequest;
import lk.serveflow.tenancy.internal.dto.RegistrationResponse;
import lk.serveflow.tenancy.internal.model.Branch;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.Restaurant;
import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.model.TenantMembership;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import lk.serveflow.tenancy.internal.repository.RestaurantRepository;
import lk.serveflow.tenancy.internal.repository.TenantMembershipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business registration (FR-009, UC-01). The user, tenant, OWNER membership, restaurant, branch and
 * audit entry are written in one transaction (NFR-014): any failure leaves nothing behind.
 */
@Service
public class RegistrationService {

    public static final String AUDIT_ACTION = "TENANT_REGISTERED";

    private final UserAccounts userAccounts;
    private final TenantCreator tenantCreator;
    private final TenantMembershipRepository memberships;
    private final RestaurantRepository restaurants;
    private final BranchRepository branches;
    private final AuditLog auditLog;

    RegistrationService(UserAccounts userAccounts, TenantCreator tenantCreator,
                        TenantMembershipRepository memberships, RestaurantRepository restaurants,
                        BranchRepository branches, AuditLog auditLog) {
        this.userAccounts = userAccounts;
        this.tenantCreator = tenantCreator;
        this.memberships = memberships;
        this.restaurants = restaurants;
        this.branches = branches;
        this.auditLog = auditLog;
    }

    @Transactional
    public RegistrationResponse register(RegisterBusinessRequest request, InetAddress clientIp) {
        RegisterBusinessRequest.Owner owner = request.owner();
        if (userAccounts.emailExists(owner.email())) {
            throw new EmailTakenException();
        }
        UserSummary user = userAccounts.createUser(new NewUser(
            owner.email(), owner.password(), owner.fullName().trim(), blankToNull(owner.phone())));

        RegisterBusinessRequest.Business business = request.business();
        Tenant tenant = tenantCreator.create(
            business.name().trim(),
            business.currencyCode() != null ? business.currencyCode() : Tenant.DEFAULT_CURRENCY,
            business.timezone() != null ? business.timezone() : Tenant.DEFAULT_TIMEZONE);

        // BR-004: OWNER memberships always cover all branches.
        memberships.save(new TenantMembership(tenant.getId(), user.id(), MembershipRole.OWNER, true));

        Restaurant restaurant = new Restaurant(tenant.getId(), request.restaurant().name().trim());
        restaurant.setDescription(blankToNull(request.restaurant().description()));
        restaurants.save(restaurant);

        RegisterBusinessRequest.BranchDetails branchDetails = request.branch();
        // BR-017: the first branch uses the tenant timezone.
        Branch branch = new Branch(tenant.getId(), restaurant.getId(), branchDetails.name().trim(),
            branchDetails.code(), tenant.getTimezone());
        branch.setAddress(blankToNull(branchDetails.address()));
        branch.setPhone(blankToNull(branchDetails.phone()));
        branch.setServiceChargeRate(rate(branchDetails.serviceChargeRate()));
        branch.setTaxRate(rate(branchDetails.taxRate()));
        branches.save(branch);

        auditLog.record(new AuditEvent(tenant.getId(), user.id(), AUDIT_ACTION, "TENANT", tenant.getId(),
            Map.of(
                "tenantId", tenant.getId().toString(),
                "userId", user.id().toString(),
                "restaurantId", restaurant.getId().toString(),
                "branchId", branch.getId().toString()),
            clientIp));

        return new RegistrationResponse(user.id(), tenant.getId(), tenant.getSlug(), restaurant.getId(), branch.getId());
    }

    /** NUMERIC(5,4); 0 when omitted (issue #14). */
    private static BigDecimal rate(BigDecimal value) {
        return (value != null ? value : BigDecimal.ZERO).setScale(4, RoundingMode.HALF_UP);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
