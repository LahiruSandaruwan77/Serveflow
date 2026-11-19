package lk.serveflow.tenancy.internal.service;

import static lk.serveflow.tenancy.internal.service.BranchValues.blankToNull;
import static lk.serveflow.tenancy.internal.service.BranchValues.rate;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.shared.persistence.ConstraintViolations;
import lk.serveflow.tenancy.api.BranchForbiddenException;
import lk.serveflow.tenancy.api.BranchNotFoundException;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.dto.BranchResponse;
import lk.serveflow.tenancy.internal.dto.CreateBranchRequest;
import lk.serveflow.tenancy.internal.exception.BranchCodeTakenException;
import lk.serveflow.tenancy.internal.exception.RestaurantNotFoundException;
import lk.serveflow.tenancy.internal.model.Branch;
import lk.serveflow.tenancy.internal.model.Restaurant;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import lk.serveflow.tenancy.internal.repository.RestaurantRepository;
import lk.serveflow.tenancy.internal.repository.TenantRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Branch list, detail and creation (FR-006, FR-012, FR-013, BR-004, issue #16). The tenant id always
 * comes from the {@link TenantContext}, never from the request.
 */
@Service
public class BranchService {

    public static final String AUDIT_ACTION_CREATED = "BRANCH_CREATED";
    static final String UQ_BRANCHES_TENANT_CODE = "uq_branches_tenant_code";

    private final TenantAccess access;
    private final BranchRepository branches;
    private final RestaurantRepository restaurants;
    private final TenantRepository tenants;
    private final AuditLog auditLog;

    BranchService(TenantAccess access, BranchRepository branches, RestaurantRepository restaurants,
                  TenantRepository tenants, AuditLog auditLog) {
        this.access = access;
        this.branches = branches;
        this.restaurants = restaurants;
        this.tenants = tenants;
        this.auditLog = auditLog;
    }

    /** Branches the caller can access, ordered by name: all of them for OWNER and all-branches members. */
    @Transactional(readOnly = true)
    public List<BranchResponse> list() {
        TenantContext context = access.current();
        List<Branch> result;
        if (context.allBranches()) {
            result = branches.findAllByTenantIdOrdered(context.tenantId());
        } else if (context.branchIds().isEmpty()) {
            result = List.of();
        } else {
            result = branches.findAllByTenantIdAndIdInOrdered(context.tenantId(), context.branchIds());
        }
        return result.stream().map(BranchResponse::of).toList();
    }

    /**
     * @throws BranchNotFoundException  if the branch is not one of this tenant's
     * @throws BranchForbiddenException if the caller is not assigned to it (BR-004)
     */
    @Transactional(readOnly = true)
    public BranchResponse get(UUID branchId) {
        TenantContext context = access.current();
        Branch branch = branches.findByTenantIdAndId(context.tenantId(), branchId)
            .orElseThrow(BranchNotFoundException::new);
        if (!context.canAccessBranch(branch.getId())) {
            throw new BranchForbiddenException();
        }
        return BranchResponse.of(branch);
    }

    /**
     * OWNER only (SRS 2.5). The restaurant must belong to the tenant; the code must be unique in the
     * tenant, enforced by {@code uq_branches_tenant_code} so concurrent requests cannot both succeed.
     */
    @Transactional
    public BranchResponse create(CreateBranchRequest request, InetAddress clientIp) {
        TenantContext context = access.requireRole(TenantRole.OWNER);
        UUID tenantId = context.tenantId();
        Restaurant restaurant = restaurants.findByTenantIdAndId(tenantId, request.restaurantId())
            .orElseThrow(RestaurantNotFoundException::new);

        // BR-017: a branch defaults to the tenant timezone.
        String timezone = request.timezone() != null
            ? request.timezone()
            : tenants.findById(tenantId).orElseThrow().getTimezone();

        Branch branch = new Branch(tenantId, restaurant.getId(), request.name().trim(), request.code(), timezone);
        branch.setAddress(blankToNull(request.address()));
        branch.setPhone(blankToNull(request.phone()));
        branch.setServiceChargeRate(rate(request.serviceChargeRate()));
        branch.setTaxRate(rate(request.taxRate()));
        try {
            branches.saveAndFlush(branch);
        } catch (DataIntegrityViolationException ex) {
            if (ConstraintViolations.isViolationOf(ex, UQ_BRANCHES_TENANT_CODE)) {
                throw new BranchCodeTakenException();
            }
            throw ex;
        }

        auditLog.record(new AuditEvent(tenantId, context.userId(), AUDIT_ACTION_CREATED, "BRANCH", branch.getId(),
            Map.of(
                "tenantId", tenantId.toString(),
                "branchId", branch.getId().toString(),
                "restaurantId", restaurant.getId().toString(),
                "code", branch.getCode()),
            clientIp));

        return BranchResponse.of(branch);
    }
}
