package lk.serveflow.tenancy.internal.service;

import static lk.serveflow.tenancy.internal.service.BranchValues.blankToNull;
import static lk.serveflow.tenancy.internal.service.BranchValues.rate;

import java.net.InetAddress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.shared.Emails;
import lk.serveflow.shared.persistence.ConstraintViolations;
import lk.serveflow.tenancy.api.BranchForbiddenException;
import lk.serveflow.tenancy.api.BranchNotFoundException;
import lk.serveflow.tenancy.api.OrderActivityPort;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.dto.BranchResponse;
import lk.serveflow.tenancy.internal.dto.CreateBranchRequest;
import lk.serveflow.tenancy.internal.dto.UpdateBranchRequest;
import lk.serveflow.tenancy.internal.exception.BranchCodeTakenException;
import lk.serveflow.tenancy.internal.exception.BranchFieldForbiddenException;
import lk.serveflow.tenancy.internal.exception.BranchHasOpenOrdersException;
import lk.serveflow.tenancy.internal.exception.RestaurantNotFoundException;
import lk.serveflow.tenancy.internal.model.Branch;
import lk.serveflow.tenancy.internal.model.BranchStatus;
import lk.serveflow.tenancy.internal.model.Restaurant;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import lk.serveflow.tenancy.internal.repository.RestaurantRepository;
import lk.serveflow.tenancy.internal.repository.TenantRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Branch list, detail, creation and edit (FR-006, FR-012, FR-013, FR-073, BR-004, issues #16, #29). The tenant id always
 * comes from the {@link TenantContext}, never from the request.
 */
@Service
public class BranchService {

    public static final String AUDIT_ACTION_CREATED = "BRANCH_CREATED";
    public static final String AUDIT_ACTION_SETTINGS_CHANGED = "BRANCH_SETTINGS_CHANGED";
    static final String UQ_BRANCHES_TENANT_CODE = "uq_branches_tenant_code";

    private final TenantAccess access;
    private final BranchRepository branches;
    private final RestaurantRepository restaurants;
    private final TenantRepository tenants;
    private final OrderActivityPort orderActivity;
    private final AuditLog auditLog;

    BranchService(TenantAccess access, BranchRepository branches, RestaurantRepository restaurants,
                  TenantRepository tenants, OrderActivityPort orderActivity, AuditLog auditLog) {
        this.access = access;
        this.branches = branches;
        this.restaurants = restaurants;
        this.tenants = tenants;
        this.orderActivity = orderActivity;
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

    /**
     * Edits a branch (FR-012, FR-013, FR-073, issue #29). Checks, in order: role OWNER or MANAGER (403
     * {@code FORBIDDEN}), branch of this tenant (404 {@code BRANCH_NOT_FOUND}), caller assigned to it
     * (403 {@code BRANCH_FORBIDDEN}), then field permissions: a MANAGER may send only the operational
     * settings, otherwise 403 {@code BRANCH_FIELD_FORBIDDEN} and nothing is changed (SRS 2.5).
     *
     * <p>Absent fields stay as they are; {@code null} clears address, phone and email. The restaurant
     * never changes. Rate changes apply only to orders created later, which snapshot them (BR-027).
     * Writes one {@code BRANCH_SETTINGS_CHANGED} audit entry listing the changed fields, or none.
     *
     * @throws BranchCodeTakenException     409 if another branch of the tenant uses the new code
     * @throws BranchHasOpenOrdersException 409 when setting it INACTIVE while it has open orders
     */
    @Transactional
    public BranchResponse update(UUID branchId, UpdateBranchRequest request, InetAddress clientIp) {
        TenantContext context = access.requireRole(TenantRole.OWNER, TenantRole.MANAGER);
        UUID tenantId = context.tenantId();
        Branch branch = branches.findByTenantIdAndId(tenantId, branchId).orElseThrow(BranchNotFoundException::new);
        if (!context.canAccessBranch(branch.getId())) {
            throw new BranchForbiddenException();
        }
        if (context.role() != TenantRole.OWNER) {
            List<String> ownerOnly = request.ownerOnlyFields();
            if (!ownerOnly.isEmpty()) {
                throw new BranchFieldForbiddenException(ownerOnly);
            }
        }
        if (request.status() != null
                && request.status().orElseThrow() == BranchStatus.INACTIVE
                && branch.getStatus() != BranchStatus.INACTIVE
                && orderActivity.branchHasOpenOrders(tenantId, branchId)) {
            throw new BranchHasOpenOrdersException();
        }

        Changes changes = new Changes();
        if (request.name() != null) {
            changes.apply("name", branch.getName(), request.name().orElseThrow().trim(), branch::setName);
        }
        if (request.code() != null) {
            changes.apply("code", branch.getCode(), request.code().orElseThrow(), branch::setCode);
        }
        if (request.address() != null) {
            changes.apply("address", branch.getAddress(), blankToNull(request.address().orElse(null)),
                branch::setAddress);
        }
        if (request.phone() != null) {
            changes.apply("phone", branch.getPhone(), blankToNull(request.phone().orElse(null)), branch::setPhone);
        }
        if (request.email() != null) {
            changes.apply("email", branch.getEmail(), Emails.normalize(blankToNull(request.email().orElse(null))),
                branch::setEmail);
        }
        if (request.timezone() != null) {
            changes.apply("timezone", branch.getTimezone(), request.timezone().orElseThrow(), branch::setTimezone);
        }
        if (request.status() != null) {
            changes.apply("status", branch.getStatus(), request.status().orElseThrow(), branch::setStatus);
        }
        if (request.serviceChargeRate() != null) {
            changes.apply("serviceChargeRate", branch.getServiceChargeRate(),
                rate(request.serviceChargeRate().orElseThrow()), branch::setServiceChargeRate);
        }
        if (request.taxRate() != null) {
            changes.apply("taxRate", branch.getTaxRate(), rate(request.taxRate().orElseThrow()), branch::setTaxRate);
        }
        if (request.qrOrderingEnabled() != null) {
            changes.apply("qrOrderingEnabled", branch.isQrOrderingEnabled(), request.qrOrderingEnabled().orElseThrow(),
                branch::setQrOrderingEnabled);
        }
        if (request.qrAutoAccept() != null) {
            changes.apply("qrAutoAccept", branch.isQrAutoAccept(), request.qrAutoAccept().orElseThrow(),
                branch::setQrAutoAccept);
        }

        if (changes.isEmpty()) {
            return BranchResponse.of(branch);
        }
        if (changes.contains("code")) {
            try {
                branches.saveAndFlush(branch);
            } catch (DataIntegrityViolationException ex) {
                if (ConstraintViolations.isViolationOf(ex, UQ_BRANCHES_TENANT_CODE)) {
                    throw new BranchCodeTakenException();
                }
                throw ex;
            }
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("tenantId", tenantId.toString());
        details.put("branchId", branchId.toString());
        details.put("restaurantId", branch.getRestaurantId().toString());
        details.put("changes", changes.asMap());
        auditLog.record(new AuditEvent(tenantId, context.userId(), AUDIT_ACTION_SETTINGS_CHANGED, "BRANCH", branchId,
            details, clientIp));
        return BranchResponse.of(branch);
    }
}
