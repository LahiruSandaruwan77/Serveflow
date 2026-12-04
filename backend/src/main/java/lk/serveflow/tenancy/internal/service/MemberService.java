package lk.serveflow.tenancy.internal.service;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.identity.api.CurrentUser;
import lk.serveflow.identity.api.IssuedResetLink;
import lk.serveflow.identity.api.PasswordResetService;
import lk.serveflow.identity.api.UserAccounts;
import lk.serveflow.identity.api.UserSummary;
import lk.serveflow.shared.Uuids;
import lk.serveflow.shared.config.FrontendLinks;
import lk.serveflow.shared.exception.ValidationFailedException;
import lk.serveflow.shared.web.PageParams;
import lk.serveflow.shared.web.PageResponse;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.internal.dto.MemberResponse;
import lk.serveflow.tenancy.internal.dto.PasswordResetLinkResponse;
import lk.serveflow.tenancy.internal.dto.UpdateMemberRequest;
import lk.serveflow.tenancy.internal.exception.BranchAssignmentRequiredException;
import lk.serveflow.tenancy.internal.exception.LastOwnerException;
import lk.serveflow.tenancy.internal.exception.MemberNotActiveException;
import lk.serveflow.tenancy.internal.exception.MemberNotFoundException;
import lk.serveflow.tenancy.internal.exception.UnknownBranchReferenceException;
import lk.serveflow.tenancy.internal.exception.UserAccountInactiveException;
import lk.serveflow.tenancy.internal.exception.UserInMultipleTenantsException;
import lk.serveflow.tenancy.internal.model.BranchMembership;
import lk.serveflow.tenancy.internal.model.BranchStatus;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.MembershipStatus;
import lk.serveflow.tenancy.internal.model.TenantMembership;
import lk.serveflow.tenancy.internal.repository.BranchMembershipRepository;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import lk.serveflow.tenancy.internal.repository.TenantMembershipRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Staff members of a tenant: list, change role, branches and status, and issue password-reset links
 * (FR-016–FR-019, FR-075, BR-003, BR-004, SRS 2.5, issue #32). Who may manage whom is decided by
 * {@link StaffPolicy}; the tenant id always comes from the {@link TenantContext}.
 *
 * <p><b>The last owner.</b> {@code CANNOT_MODIFY_SELF} alone does not protect a tenant: two owners
 * could demote or deactivate each other at the same moment. A change that could remove an active
 * owner therefore first locks the tenant's ACTIVE OWNER memberships (ordered by id, then the target),
 * applies the change, and counts again; if no ACTIVE OWNER would remain it is 409 {@code LAST_OWNER}
 * and the transaction rolls back. Every request takes the owner locks before the target lock, so they
 * cannot deadlock each other.
 *
 * <p>Each change is one transaction with its audit entries (FR-068): one per kind of change that
 * actually happened, with the target's membership and user ids and the old and new values. A request
 * that changes nothing writes nothing. Reset links are audited by {@link PasswordResetService} itself
 * ({@code PASSWORD_RESET_ISSUED}); the link is never stored, logged or audited.
 */
@Service
public class MemberService {

    public static final String MEMBERSHIP_ROLE_CHANGED = "MEMBERSHIP_ROLE_CHANGED";
    public static final String MEMBERSHIP_BRANCHES_CHANGED = "MEMBERSHIP_BRANCHES_CHANGED";
    public static final String MEMBERSHIP_DEACTIVATED = "MEMBERSHIP_DEACTIVATED";
    public static final String MEMBERSHIP_ACTIVATED = "MEMBERSHIP_ACTIVATED";
    static final String ENTITY_TYPE = InvitationRedemptionService.MEMBERSHIP_ENTITY_TYPE;

    /** {@code sort} values of the list endpoint; sorted in memory by {@link #comparator}. */
    static final PageParams.Sorting SORTING = PageParams.Sorting.of("fullName", Sort.Direction.ASC,
        "fullName", "email", "role", "status", "lastLoginAt");

    private final StaffPolicy policy;
    private final TenantMembershipRepository memberships;
    private final BranchMembershipRepository branchMemberships;
    private final BranchRepository branches;
    private final UserAccounts userAccounts;
    private final CurrentUser currentUser;
    private final PasswordResetService passwordResets;
    private final AuditLog auditLog;
    private final FrontendLinks links;

    MemberService(StaffPolicy policy, TenantMembershipRepository memberships,
                  BranchMembershipRepository branchMemberships, BranchRepository branches, UserAccounts userAccounts,
                  CurrentUser currentUser, PasswordResetService passwordResets, AuditLog auditLog,
                  FrontendLinks links) {
        this.policy = policy;
        this.memberships = memberships;
        this.branchMemberships = branchMemberships;
        this.branches = branches;
        this.userAccounts = userAccounts;
        this.currentUser = currentUser;
        this.passwordResets = passwordResets;
        this.auditLog = auditLog;
        this.links = links;
    }

    // ------------------------------------------------------------------- list

    /**
     * One page of the tenant's members, inactive ones included (FR-018). OWNER sees everyone; a
     * MANAGER sees only the members they may manage ({@link StaffPolicy#canManage}). {@code branchId}
     * matches members assigned to that branch and every all-branches member.
     *
     * @throws ValidationFailedException 400 for an unknown {@code role} or {@code status}, a malformed
     *                                   {@code branchId}, or bad paging parameters
     */
    @Transactional(readOnly = true)
    public PageResponse<MemberResponse> list(String role, String status, String branchId, String page, String size,
                                             String sort) {
        TenantContext context = policy.requireStaffManager();
        Map<String, String> errors = new LinkedHashMap<>();
        Pageable pageable = null;
        try {
            pageable = PageParams.parse(page, size, sort, SORTING);
        } catch (ValidationFailedException ex) {
            errors.putAll(ex.getErrors());
        }
        MembershipRole roleFilter = parseEnum(role, MembershipRole.class, "role", errors);
        MembershipStatus statusFilter = parseEnum(status, MembershipStatus.class, "status", errors);
        UUID branchFilter = null;
        if (branchId != null && !branchId.isBlank()) {
            branchFilter = Uuids.parse(branchId.trim()).orElse(null);
            if (branchFilter == null) {
                errors.put("branchId", "must be a branch id");
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }

        // Three queries whatever the number of members (NFR-011): memberships, their branches, their
        // users. A tenant has tens of staff, not thousands, so the branch filter, the manager's scope,
        // the sort and the page are applied in memory rather than in SQL across two modules' tables.
        UUID tenantId = context.tenantId();
        List<TenantMembership> found = memberships.findForStaffList(tenantId, roleFilter, statusFilter);
        Map<UUID, List<UUID>> branchesByMembership = found.isEmpty() ? Map.of()
            : branchMemberships.findAllByTenantIdAndMembershipIdIn(tenantId,
                    found.stream().map(TenantMembership::getId).toList()).stream()
                .collect(Collectors.groupingBy(BranchMembership::getMembershipId,
                    Collectors.mapping(BranchMembership::getBranchId, Collectors.toList())));
        Map<UUID, UserSummary> users = userAccounts.findUsers(found.stream().map(TenantMembership::getUserId).toList())
            .stream().collect(Collectors.toMap(UserSummary::id, Function.identity()));

        UUID branch = branchFilter;
        List<MemberResponse> rows = found.stream()
            .filter(m -> users.containsKey(m.getUserId()))
            .filter(m -> {
                List<UUID> assigned = branchesByMembership.getOrDefault(m.getId(), List.of());
                return (branch == null || m.isAllBranches() || assigned.contains(branch))
                    && policy.canManage(context, m.getRole(), m.isAllBranches(), assigned);
            })
            .map(m -> MemberResponse.of(m, branchesByMembership.getOrDefault(m.getId(), List.of()),
                users.get(m.getUserId())))
            .sorted(comparator(pageable.getSort()))
            .toList();

        int pageSize = pageable.getPageSize();
        int from = (int) Math.min((long) pageable.getPageNumber() * pageSize, rows.size());
        int to = Math.min(from + pageSize, rows.size());
        int totalPages = (rows.size() + pageSize - 1) / pageSize;
        return new PageResponse<>(rows.subList(from, to), pageable.getPageNumber(), pageSize, rows.size(), totalPages);
    }

    // ----------------------------------------------------------------- update

    /**
     * Changes a member's role, branches and/or status (FR-016–FR-018). Checks, in order: OWNER or
     * MANAGER (403 {@code FORBIDDEN}); member of this tenant (404 {@code MEMBER_NOT_FOUND}); not the
     * caller (403 {@code CANNOT_MODIFY_SELF}); the caller may manage the member as it is (403
     * {@code MEMBER_OUT_OF_SCOPE}); the caller may grant the new role (403 {@code ROLE_NOT_ALLOWED});
     * the new branch set is well formed (400 {@code VALIDATION_FAILED} for duplicates, 422
     * {@code BRANCH_ASSIGNMENT_REQUIRED} when empty or missing) and made of active branches of the
     * tenant (422 {@code BRANCH_NOT_FOUND}); within the caller's own branches (403
     * {@code BRANCH_FORBIDDEN}); activation needs an ACTIVE user account (409
     * {@code USER_ACCOUNT_INACTIVE}); an ACTIVE OWNER must remain (409 {@code LAST_OWNER}).
     */
    @Transactional
    public MemberResponse update(UUID membershipId, UpdateMemberRequest request, InetAddress clientIp) {
        TenantContext context = policy.requireStaffManager();
        UUID tenantId = context.tenantId();
        if (mayRemoveAnOwner(request)) {
            memberships.lockActiveOwnerIds(tenantId);   // before the target's lock: same order everywhere
        }
        TenantMembership member = memberships.findForUpdateByTenantIdAndId(tenantId, membershipId)
            .orElseThrow(MemberNotFoundException::new);
        policy.checkNotSelf(currentUser.id(), member.getUserId());
        List<UUID> oldBranchIds = assignedBranches(member);
        policy.checkCanManageMember(context, member.getRole(), member.isAllBranches(), oldBranchIds);

        MembershipRole oldRole = member.getRole();
        boolean oldAllBranches = member.isAllBranches();
        MembershipStatus oldStatus = member.getStatus();

        MembershipRole newRole = valueOr(request.role(), oldRole);
        policy.checkRole(context, newRole);

        boolean newAllBranches;
        List<UUID> newBranchIds;
        if (newRole == MembershipRole.OWNER) {
            newAllBranches = true;   // BR-004; any branchIds sent are ignored
            newBranchIds = List.of();
        } else {
            boolean leavingOwner = oldRole == MembershipRole.OWNER;
            newAllBranches = request.allBranches() != null ? request.allBranches().orElseThrow()
                : !leavingOwner && oldAllBranches;
            List<UUID> requested = request.branchIds() == null ? null : request.branchIds().orElseThrow();
            if (newAllBranches) {
                newBranchIds = List.of();   // branchIds is ignored, as for invitations
            } else if (requested != null) {
                newBranchIds = requireBranchList(requested);
                requireActiveBranches(tenantId, newBranchIds);   // existence before access (FR-007)
            } else if (leavingOwner || oldAllBranches) {
                throw new BranchAssignmentRequiredException();
            } else {
                newBranchIds = oldBranchIds;
            }
        }
        policy.checkBranches(context, newAllBranches, newBranchIds);

        MembershipStatus newStatus = valueOr(request.status(), oldStatus);
        if (newStatus == MembershipStatus.ACTIVE && oldStatus != MembershipStatus.ACTIVE
                && !userAccounts.findUser(member.getUserId()).map(UserSummary::isActive).orElse(false)) {
            throw new UserAccountInactiveException();
        }

        List<AuditEvent> events = new ArrayList<>();
        if (newRole != oldRole) {
            member.setRole(newRole);
            Map<String, Object> details = details(member);
            details.put("oldRole", oldRole.name());
            details.put("newRole", newRole.name());
            events.add(event(context, MEMBERSHIP_ROLE_CHANGED, member, details, clientIp));
        }
        if (newAllBranches != oldAllBranches || !Set.copyOf(newBranchIds).equals(Set.copyOf(oldBranchIds))) {
            member.setAllBranches(newAllBranches);
            // Replaced, never merged. The delete flushes the role change first (an OWNER → CASHIER row
            // must already have all_branches = false before it gets branch rows, BR-004).
            branchMemberships.deleteAllByTenantIdAndMembershipId(tenantId, member.getId());
            for (UUID branchId : newBranchIds) {
                branchMemberships.save(new BranchMembership(tenantId, member.getId(), branchId));
            }
            Map<String, Object> details = details(member);
            details.put("oldAllBranches", oldAllBranches);
            details.put("newAllBranches", newAllBranches);
            details.put("oldBranchIds", sortedStrings(oldBranchIds));
            details.put("newBranchIds", sortedStrings(newBranchIds));
            events.add(event(context, MEMBERSHIP_BRANCHES_CHANGED, member, details, clientIp));
        }
        if (newStatus != oldStatus) {
            // Applies from the member's next request: the tenant context is read on every request
            // (FR-008). Their sessions and other tenants are untouched.
            member.setStatus(newStatus);
            Map<String, Object> details = details(member);
            details.put("oldStatus", oldStatus.name());
            details.put("newStatus", newStatus.name());
            events.add(event(context, newStatus == MembershipStatus.INACTIVE ? MEMBERSHIP_DEACTIVATED
                : MEMBERSHIP_ACTIVATED, member, details, clientIp));
        }

        if (oldRole == MembershipRole.OWNER && oldStatus == MembershipStatus.ACTIVE
                && (newRole != MembershipRole.OWNER || newStatus != MembershipStatus.ACTIVE)) {
            // The owner rows were locked above (mayRemoveAnOwner), so this count sees every
            // concurrent change that committed first.
            memberships.saveAndFlush(member);
            if (memberships.countByTenantIdAndRoleAndStatus(tenantId, MembershipRole.OWNER, MembershipStatus.ACTIVE)
                    == 0) {
                throw new LastOwnerException();   // rolls the whole change back
            }
        }

        events.forEach(auditLog::record);
        UserSummary user = userAccounts.findUser(member.getUserId()).orElseThrow();
        return MemberResponse.of(member, newBranchIds, user);
    }

    // ------------------------------------------------------- password reset

    /**
     * Issues a password-reset link for a member (FR-075, D4). Same target and scope rules as
     * {@link #update}; then the membership and the user must be ACTIVE (409 {@code MEMBER_NOT_ACTIVE})
     * and the user must belong to no other tenant (409 {@code USER_IN_MULTIPLE_TENANTS}), since the
     * new password would open those tenants too. Revokes the user's earlier unused links.
     */
    @Transactional
    public PasswordResetLinkResponse issuePasswordReset(UUID membershipId, InetAddress clientIp) {
        TenantContext context = policy.requireStaffManager();
        UUID tenantId = context.tenantId();
        TenantMembership member = memberships.findForUpdateByTenantIdAndId(tenantId, membershipId)
            .orElseThrow(MemberNotFoundException::new);
        UUID issuedBy = currentUser.id();
        policy.checkNotSelf(issuedBy, member.getUserId());
        policy.checkCanManageMember(context, member.getRole(), member.isAllBranches(), assignedBranches(member));

        boolean userActive = userAccounts.findUser(member.getUserId()).map(UserSummary::isActive).orElse(false);
        if (member.getStatus() != MembershipStatus.ACTIVE || !userActive) {
            throw new MemberNotActiveException();
        }
        if (memberships.existsByUserIdAndTenantIdNot(member.getUserId(), tenantId)) {
            throw new UserInMultipleTenantsException();
        }

        IssuedResetLink link = passwordResets.issue(tenantId, issuedBy, member.getUserId(), clientIp);
        return new PasswordResetLinkResponse(links.passwordReset(link.rawToken()), link.expiresAt());
    }

    // ---------------------------------------------------------------- helpers

    /** Whether the request could turn some ACTIVE OWNER into a non-owner or an INACTIVE member. */
    private static boolean mayRemoveAnOwner(UpdateMemberRequest request) {
        boolean demotes = request.role() != null && request.role().orElse(MembershipRole.OWNER) != MembershipRole.OWNER;
        boolean deactivates = request.status() != null && request.status().orElse(null) == MembershipStatus.INACTIVE;
        return demotes || deactivates;
    }

    private List<UUID> assignedBranches(TenantMembership member) {
        return member.isAllBranches() ? List.of()
            : List.copyOf(branchMemberships.findBranchIds(member.getTenantId(), member.getId()));
    }

    /**
     * Absent field: the current value. An explicit JSON null never gets here: the request's
     * {@code @NotNull} elements reject it with 400.
     */
    private static <T> T valueOr(Optional<T> field, T current) {
        return field == null ? current : field.orElseThrow();
    }

    /** At least one branch (422) and no duplicates (400, as for invitations). */
    private static List<UUID> requireBranchList(List<UUID> branchIds) {
        if (branchIds.isEmpty()) {
            throw new BranchAssignmentRequiredException();
        }
        if (new HashSet<>(branchIds).size() != branchIds.size()) {
            throw ValidationFailedException.of("branchIds", "must not contain duplicates");
        }
        return List.copyOf(branchIds);
    }

    /** Every id an ACTIVE branch of this tenant; unknown, inactive and foreign ids look the same (422). */
    private void requireActiveBranches(UUID tenantId, List<UUID> branchIds) {
        if (branches.countByTenantIdAndIdInAndStatus(tenantId, branchIds, BranchStatus.ACTIVE) != branchIds.size()) {
            throw new UnknownBranchReferenceException();
        }
    }

    private static AuditEvent event(TenantContext context, String action, TenantMembership member,
                                    Map<String, Object> details, InetAddress clientIp) {
        return new AuditEvent(context.tenantId(), context.userId(), action, ENTITY_TYPE, member.getId(), details,
            clientIp);
    }

    /** The target's ids; each caller adds the old and new values. Never secrets (FR-068). */
    private static Map<String, Object> details(TenantMembership member) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("membershipId", member.getId().toString());
        details.put("userId", member.getUserId().toString());
        return details;
    }

    private static List<String> sortedStrings(List<UUID> ids) {
        return ids.stream().map(UUID::toString).sorted().toList();
    }

    private static <E extends Enum<E>> E parseEnum(String value, Class<E> type, String name,
                                                   Map<String, String> errors) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            errors.put(name, "must be one of " + Arrays.stream(type.getEnumConstants())
                .map(Enum::name).collect(Collectors.joining(", ")));
            return null;
        }
    }

    /**
     * The order of {@code sort} (from {@link PageParams}, ending with the {@code id} tie-breaker), as
     * PostgreSQL would sort it: names ignoring case, enums by name, and a missing {@code lastLoginAt}
     * last when ascending and first when descending.
     */
    static Comparator<MemberResponse> comparator(Sort sort) {
        Comparator<MemberResponse> result = null;
        for (Sort.Order order : sort) {
            Comparator<MemberResponse> next = switch (order.getProperty()) {
                case "fullName" -> Comparator.comparing(MemberResponse::fullName, String.CASE_INSENSITIVE_ORDER);
                case "email" -> Comparator.comparing(MemberResponse::email);
                case "role" -> Comparator.comparing(member -> member.role().name());
                case "status" -> Comparator.comparing(member -> member.status().name());
                case "lastLoginAt" -> Comparator.comparing(MemberResponse::lastLoginAt,
                    Comparator.nullsLast(Comparator.naturalOrder()));
                case "id" -> Comparator.comparing(member -> member.membershipId().toString());
                default -> throw new IllegalStateException("Unsortable property " + order.getProperty());
            };
            if (order.isDescending()) {
                next = next.reversed();
            }
            result = result == null ? next : result.thenComparing(next);
        }
        return result;
    }
}
