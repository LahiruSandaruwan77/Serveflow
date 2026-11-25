package lk.serveflow.tenancy.internal.service;

import java.util.UUID;

import lk.serveflow.shared.exception.ForbiddenException;
import lk.serveflow.tenancy.api.BranchForbiddenException;
import lk.serveflow.tenancy.api.BranchNotFoundException;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Reads the {@link TenantContext} that {@code TenantContextInterceptor} stored on the current
 * request, and performs the role and branch checks of {@link TenantAccess}.
 */
@Service
public class TenantAccessService implements TenantAccess {

    /** Request attribute holding the resolved {@link TenantContext}. */
    public static final String CONTEXT_ATTRIBUTE = TenantAccessService.class.getName() + ".context";

    private final BranchRepository branches;

    TenantAccessService(BranchRepository branches) {
        this.branches = branches;
    }

    @Override
    public TenantContext current() {
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        Object context = request == null
            ? null
            : request.getAttribute(CONTEXT_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (context instanceof TenantContext tenantContext) {
            return tenantContext;
        }
        throw new IllegalStateException("No tenant context: not a /api/v1/tenants/{tenantId}/** request");
    }

    @Override
    public TenantContext requireRole(TenantRole... allowed) {
        TenantContext context = current();
        if (!context.hasRole(allowed)) {
            throw new ForbiddenException();
        }
        return context;
    }

    @Override
    public void requireBranch(UUID branchId) {
        check(current(), branchId);
    }

    /** Existence in the tenant first, so another tenant's branch is a 404, never a 403 (FR-007). */
    void check(TenantContext context, UUID branchId) {
        if (branchId == null || !branches.existsByTenantIdAndId(context.tenantId(), branchId)) {
            throw new BranchNotFoundException();
        }
        if (!context.canAccessBranch(branchId)) {
            throw new BranchForbiddenException();
        }
    }
}
