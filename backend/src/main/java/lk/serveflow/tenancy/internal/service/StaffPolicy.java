package lk.serveflow.tenancy.internal.service;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

import lk.serveflow.shared.exception.ForbiddenException;
import lk.serveflow.tenancy.api.BranchForbiddenException;
import lk.serveflow.tenancy.api.TenantAccess;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.exception.CannotModifySelfException;
import lk.serveflow.tenancy.internal.exception.MemberOutOfScopeException;
import lk.serveflow.tenancy.internal.exception.RoleNotAllowedException;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import org.springframework.stereotype.Component;

/**
 * Who may grant which role and branches to staff, and who may manage which member (SRS 2.5, BR-004,
 * FR-016–FR-018, FR-075). Used for invitations and for members (list, change, reset link), so the
 * rules live in one place.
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
     * may act on an existing invitation or membership. For a membership this is "may this caller
     * manage this member": an OWNER manages everyone; a MANAGER only CASHIER and KITCHEN_STAFF members
     * whose branches all lie within the manager's own (an all-branches member only if the manager has
     * all branches).
     */
    public boolean canManage(TenantContext caller, MembershipRole role, boolean allBranches,
                             Collection<UUID> branchIds) {
        return mayGrantRole(caller, role) && mayGrantBranches(caller, allBranches || role == MembershipRole.OWNER,
            branchIds);
    }

    /**
     * Checks that the caller may manage an existing member in its current state (FR-018, SRS 2.5).
     * The state after a change is checked with {@link #checkRole} and {@link #checkBranches}.
     *
     * @throws MemberOutOfScopeException 403 {@code MEMBER_OUT_OF_SCOPE} otherwise
     */
    public void checkCanManageMember(TenantContext caller, MembershipRole role, boolean allBranches,
                                     Collection<UUID> branchIds) {
        if (!canManage(caller, role, allBranches, branchIds)) {
            throw new MemberOutOfScopeException();
        }
    }

    /**
     * Nobody changes their own membership or issues a reset link for themselves (FR-018, FR-075). A
     * user's own password goes through {@code POST /me/password}, which checks the current one.
     *
     * @param callerUserId the authenticated user ({@code CurrentUser.id()})
     * @throws CannotModifySelfException 403 {@code CANNOT_MODIFY_SELF} if the target is the caller
     */
    public void checkNotSelf(UUID callerUserId, UUID targetUserId) {
        if (callerUserId.equals(targetUserId)) {
            throw new CannotModifySelfException();
        }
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
