package lk.serveflow.tenancy.internal.service;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

import lk.serveflow.shared.exception.ForbiddenException;
import lk.serveflow.tenancy.api.BranchForbiddenException;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.exception.RoleNotAllowedException;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import org.springframework.stereotype.Component;

/**
 * Who may grant which role and branches to staff (SRS 2.5, BR-004, FR-016, FR-017). Used for
 * invitations and, later, for changing members' roles and branches, so the rule lives in one place.
 *
 * <ul>
 *   <li>OWNER: any role, any branches. An OWNER grant always has all branches.</li>
 *   <li>MANAGER: only CASHIER and KITCHEN_STAFF, only branches the manager can access, and all
 *       branches only if the manager's own membership has them.</li>
 *   <li>CASHIER, KITCHEN_STAFF: nothing.</li>
 * </ul>
 *
 * <p>Branch ids passed here must already be checked to be active branches of the tenant; this class
 * decides only whether the caller may grant them.
 */
@Component
public class StaffPolicy {

    /** Roles a MANAGER may grant (SRS 2.5). */
    static final Set<MembershipRole> MANAGER_GRANTABLE = Set.of(MembershipRole.CASHIER, MembershipRole.KITCHEN_STAFF);

    private final TenantAccess access;

    StaffPolicy(TenantAccess access) {
        this.access = access;
    }

    /**
     * The caller's context if they may manage staff at all.
     *
     * @throws ForbiddenException 403 {@code FORBIDDEN} for CASHIER and KITCHEN_STAFF
     */
    public TenantContext requireStaffManager() {
        return access.requireRole(TenantRole.OWNER, TenantRole.MANAGER);
    }

    /**
     * @throws RoleNotAllowedException 403 {@code ROLE_NOT_ALLOWED} if the caller may not grant
     *                                 {@code role}
     */
    public void checkRole(TenantContext caller, MembershipRole role) {
        if (!mayGrantRole(caller, role)) {
            throw new RoleNotAllowedException();
        }
    }

    /**
     * @param allBranches already {@code true} for an OWNER grant
     * @throws BranchForbiddenException 403 {@code BRANCH_FORBIDDEN} if the grant reaches beyond the
     *                                  caller's own branches
     */
    public void checkBranches(TenantContext caller, boolean allBranches, Collection<UUID> branchIds) {
        if (!mayGrantBranches(caller, allBranches, branchIds)) {
            throw new BranchForbiddenException();
        }
    }

    /**
     * Whether the caller could have made this grant: used to scope lists and to decide whether they
     * may act on an existing invitation (or, later, membership).
     */
    public boolean canManage(TenantContext caller, MembershipRole role, boolean allBranches,
                             Collection<UUID> branchIds) {
        return mayGrantRole(caller, role) && mayGrantBranches(caller, allBranches || role == MembershipRole.OWNER,
            branchIds);
    }

    private static boolean mayGrantRole(TenantContext caller, MembershipRole role) {
        return switch (caller.role()) {
            case OWNER -> true;
            case MANAGER -> MANAGER_GRANTABLE.contains(role);
            case CASHIER, KITCHEN_STAFF -> false;
        };
    }

    private static boolean mayGrantBranches(TenantContext caller, boolean allBranches,
                                            Collection<UUID> branchIds) {
        if (caller.allBranches()) {
            return true;   // OWNER, or a MANAGER with all branches
        }
        if (allBranches) {
            return false;
        }
        return branchIds.stream().allMatch(caller::canAccessBranch);
    }
}
