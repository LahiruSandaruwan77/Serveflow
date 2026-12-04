package lk.serveflow.tenancy.internal.service;

import java.net.InetAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.identity.api.UserAccounts;
import lk.serveflow.shared.Emails;
import lk.serveflow.shared.config.FrontendLinks;
import lk.serveflow.shared.config.ServeflowProperties;
import lk.serveflow.shared.exception.ValidationFailedException;
import lk.serveflow.shared.persistence.ConstraintViolations;
import lk.serveflow.shared.web.PageParams;
import lk.serveflow.shared.web.PageResponse;
import lk.serveflow.tenancy.api.InvitationNotifier;
import lk.serveflow.tenancy.api.IssuedInvitation;
import lk.serveflow.tenancy.api.TenantContext;
import lk.serveflow.tenancy.api.TenantRole;
import lk.serveflow.tenancy.internal.dto.InvitationListItem;
import lk.serveflow.tenancy.internal.dto.InvitationResponse;
import lk.serveflow.tenancy.internal.dto.IssueInvitationRequest;
import lk.serveflow.tenancy.internal.exception.AlreadyAMemberException;
import lk.serveflow.tenancy.internal.exception.InvitationNotFoundException;
import lk.serveflow.tenancy.internal.exception.InvitationNotPendingException;
import lk.serveflow.tenancy.internal.exception.InvitationOutOfScopeException;
import lk.serveflow.tenancy.internal.exception.InvitationPendingException;
import lk.serveflow.tenancy.internal.exception.UnknownBranchReferenceException;
import lk.serveflow.tenancy.internal.model.BranchStatus;
import lk.serveflow.tenancy.internal.model.InvitationStatus;
import lk.serveflow.tenancy.internal.model.MembershipRole;
import lk.serveflow.tenancy.internal.model.MembershipStatus;
import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.model.UserInvitation;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import lk.serveflow.tenancy.internal.repository.TenantMembershipRepository;
import lk.serveflow.tenancy.internal.repository.TenantRepository;
import lk.serveflow.tenancy.internal.repository.UserInvitationRepository;
import lk.serveflow.tenancy.internal.repository.UserInvitationRepository.Scope;
import lk.serveflow.tenancy.internal.repository.UserInvitationRepository.StatusFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Staff invitations, inviter side: issue, list, resend and revoke (FR-015–FR-017, FR-074, BR-036,
 * UC-10). The invitee side is {@link InvitationRedemptionService}. Who may grant what is decided by
 * {@link StaffPolicy}; the tenant id always comes from the {@link TenantContext}.
 *
 * <p>Each action is one transaction with its audit entry (FR-068). Audit details never contain the
 * token, the link or the hash. The new link is handed to {@link InvitationNotifier} only after the
 * transaction commits, and a notifier failure never fails the request.
 *
 * <p>Invitations live in tenancy, not identity (which the SRS lists them under), because accepting
 * one creates a membership: tenancy already depends on {@code identity.api}, and identity must not
 * depend on tenancy.
 */
@Service
public class InvitationService {

    public static final String INVITATION_ISSUED = "INVITATION_ISSUED";
    public static final String INVITATION_RESENT = "INVITATION_RESENT";
    public static final String INVITATION_REVOKED = "INVITATION_REVOKED";
    static final String ENTITY_TYPE = "INVITATION";
    static final String UQ_USER_INVITATIONS_PENDING = "uq_user_invitations_pending";

    /** {@code sort} values of the list endpoint → columns of {@code user_invitations}. */
    static final PageParams.Sorting SORTING = new PageParams.Sorting(
        Map.of("createdAt", "created_at", "email", "email", "expiresAt", "expires_at"),
        "createdAt", Sort.Direction.DESC);

    private static final Logger log = LoggerFactory.getLogger(InvitationService.class);

    private final StaffPolicy policy;
    private final UserInvitationRepository invitations;
    private final BranchRepository branches;
    private final TenantMembershipRepository memberships;
    private final TenantRepository tenants;
    private final UserAccounts userAccounts;
    private final AuditLog auditLog;
    private final FrontendLinks links;
    private final InvitationNotifier notifier;
    private final Clock clock;
    private final Duration ttl;

    InvitationService(StaffPolicy policy, UserInvitationRepository invitations, BranchRepository branches,
                      TenantMembershipRepository memberships, TenantRepository tenants, UserAccounts userAccounts,
                      AuditLog auditLog, FrontendLinks links, InvitationNotifier notifier, Clock clock,
                      ServeflowProperties properties) {
        this.policy = policy;
        this.invitations = invitations;
        this.branches = branches;
        this.memberships = memberships;
        this.tenants = tenants;
        this.userAccounts = userAccounts;
        this.auditLog = auditLog;
        this.links = links;
        this.notifier = notifier;
        this.clock = clock;
        this.ttl = properties.invitations().ttl();
    }

    // ------------------------------------------------------------------ issue

    /**
     * Issues an invitation (BR-036 "Issue"). Checks, in order: OWNER or MANAGER (403
     * {@code FORBIDDEN}); branch list shape (400 {@code VALIDATION_FAILED}); role allowed (403
     * {@code ROLE_NOT_ALLOWED}); branches exist and are active (422 {@code BRANCH_NOT_FOUND});
     * branches within the caller's own (403 {@code BRANCH_FORBIDDEN}); no ACTIVE membership for the
     * email (409 {@code ALREADY_A_MEMBER}); no usable invitation for it (409
     * {@code INVITATION_PENDING}). A PENDING row past expiry is set EXPIRED and replaced.
     */
    @Transactional
    public InvitationResponse issue(IssueInvitationRequest request, InetAddress clientIp) {
        TenantContext context = policy.requireStaffManager();
        UUID tenantId = context.tenantId();
        MembershipRole role = request.role();
        boolean allBranches = role == MembershipRole.OWNER || request.allBranchesRequested();
        List<UUID> branchIds = allBranches ? List.of() : requireBranchList(request.branchIds());

        policy.checkRole(context, role);
        if (!allBranches) {
            requireActiveBranches(tenantId, branchIds);
        }
        policy.checkBranches(context, allBranches, branchIds);

        String email = Emails.normalize(request.email());
        userAccounts.findByEmail(email)
            .flatMap(user -> memberships.findByTenantIdAndUserId(tenantId, user.id()))
            .filter(membership -> membership.getStatus() == MembershipStatus.ACTIVE)
            .ifPresent(membership -> {
                throw new AlreadyAMemberException();
            });

        Instant now = now();
        invitations.findPendingForUpdate(tenantId, email).ifPresent(pending -> {
            if (!pending.isExpiredAt(now)) {
                throw new InvitationPendingException();
            }
            // Flushed now: Hibernate runs inserts before updates, and the new row needs this one gone
            // from uq_user_invitations_pending first. Not audited (BR-036: expiry is not an action).
            pending.setStatus(InvitationStatus.EXPIRED);
            invitations.saveAndFlush(pending);
        });

        return create(context, email, role, allBranches, branchIds, now, INVITATION_ISSUED, null, clientIp);
    }

    // ------------------------------------------------------------------- list

    /**
     * The tenant's invitations, newest first by default. OWNER sees all; a MANAGER sees only those
     * they could have issued (SRS 2.5). {@code status} filters by effective status (BR-036).
     *
     * @throws ValidationFailedException 400 for an unknown {@code status} or bad paging parameters
     */
    @Transactional(readOnly = true)
    public PageResponse<InvitationListItem> list(String status, String page, String size, String sort) {
        TenantContext context = policy.requireStaffManager();
        Map<String, String> errors = new LinkedHashMap<>();
        Pageable pageable = null;
        try {
            pageable = PageParams.parse(page, size, sort, SORTING);
        } catch (ValidationFailedException ex) {
            errors.putAll(ex.getErrors());
        }
        StatusFilter filter = parseStatus(status);
        if (filter == null) {
            errors.put("status", "must be one of PENDING, ACCEPTED, REVOKED, EXPIRED");
        }
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }

        Scope scope;
        if (context.role() == TenantRole.OWNER) {
            scope = Scope.ALL;
        } else if (context.allBranches()) {
            scope = Scope.STAFF_ANY_BRANCHES;
        } else {
            scope = Scope.STAFF_IN_BRANCHES;
        }
        String branchesJson = scope == Scope.STAFF_IN_BRANCHES ? jsonArray(context.branchIds()) : "[]";

        Instant now = now();
        return PageResponse.of(
            invitations.search(context.tenantId(), filter.name(), now, scope.name(), branchesJson, pageable),
            invitation -> InvitationListItem.of(invitation, now));
    }

    // ----------------------------------------------------------------- resend

    /**
     * Replaces a PENDING invitation with a new one: new id, token and expiry, same email, role and
     * branches (BR-036 "Resend"). The old row becomes REVOKED, or EXPIRED if past expiry, so its link
     * stops working. Checks: invitation of this tenant (404 {@code INVITATION_NOT_FOUND}), within the
     * caller's scope (403 {@code INVITATION_OUT_OF_SCOPE}), PENDING (409
     * {@code INVITATION_NOT_PENDING}).
     */
    @Transactional
    public InvitationResponse resend(UUID invitationId, InetAddress clientIp) {
        TenantContext context = policy.requireStaffManager();
        UserInvitation old = lockInScope(context, invitationId);
        if (old.getStatus() != InvitationStatus.PENDING) {
            throw new InvitationNotPendingException();
        }
        Instant now = now();
        old.setStatus(old.isExpiredAt(now) ? InvitationStatus.EXPIRED : InvitationStatus.REVOKED);
        invitations.saveAndFlush(old);   // before the insert, see issue()
        return create(context, old.getEmail(), old.getRole(), old.isAllBranches(), old.getBranchIds(), now,
            INVITATION_RESENT, old.getId(), clientIp);
    }

    // ----------------------------------------------------------------- revoke

    /**
     * Revokes a usable invitation (BR-036 "Revoke"). Same checks as {@link #resend}; an invitation
     * that is not usable, including a PENDING one past expiry, is 409 {@code INVITATION_NOT_PENDING}.
     */
    @Transactional
    public void revoke(UUID invitationId, InetAddress clientIp) {
        TenantContext context = policy.requireStaffManager();
        UserInvitation invitation = lockInScope(context, invitationId);
        if (!invitation.isUsableAt(now())) {
            throw new InvitationNotPendingException();
        }
        invitation.setStatus(InvitationStatus.REVOKED);
        auditLog.record(new AuditEvent(context.tenantId(), context.userId(), INVITATION_REVOKED, ENTITY_TYPE,
            invitation.getId(), details(invitation), clientIp));
    }

    // ---------------------------------------------------------------- helpers

    private UserInvitation lockInScope(TenantContext context, UUID invitationId) {
        UserInvitation invitation = invitations.findForUpdateByTenantIdAndId(context.tenantId(), invitationId)
            .orElseThrow(InvitationNotFoundException::new);
        if (!policy.canManage(context, invitation.getRole(), invitation.isAllBranches(), invitation.getBranchIds())) {
            throw new InvitationOutOfScopeException();
        }
        return invitation;
    }

    private InvitationResponse create(TenantContext context, String email, MembershipRole role, boolean allBranches,
                                      List<UUID> branchIds, Instant now, String action, UUID replacedInvitationId,
                                      InetAddress clientIp) {
        UUID tenantId = context.tenantId();
        String rawToken = InvitationTokens.newRawToken();
        UserInvitation invitation = new UserInvitation(tenantId, email, role, allBranches, branchIds,
            InvitationTokens.hash(rawToken), context.userId(), now, now.plus(ttl));
        try {
            invitations.saveAndFlush(invitation);
        } catch (DataIntegrityViolationException ex) {
            // A concurrent issue for the same email committed first (BR-036): never two open rows.
            if (ConstraintViolations.isViolationOf(ex, UQ_USER_INVITATIONS_PENDING)) {
                throw new InvitationPendingException();
            }
            throw ex;
        }

        Map<String, Object> details = details(invitation);
        if (replacedInvitationId != null) {
            details.put("replacedInvitationId", replacedInvitationId.toString());
        }
        auditLog.record(new AuditEvent(tenantId, context.userId(), action, ENTITY_TYPE, invitation.getId(), details,
            clientIp));

        String inviteUrl = links.invitation(rawToken);
        String tenantName = tenants.findById(tenantId).map(Tenant::getName).orElse(null);
        notifyAfterCommit(new IssuedInvitation(invitation.getId(), tenantId, tenantName, email,
            TenantRole.valueOf(role.name()), inviteUrl, invitation.getExpiresAt()));
        return InvitationResponse.of(invitation, now, inviteUrl);
    }

    /** Audit details (FR-068). Never the token, the link or the hash. */
    static Map<String, Object> details(UserInvitation invitation) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("invitationId", invitation.getId().toString());
        details.put("email", invitation.getEmail());
        details.put("role", invitation.getRole().name());
        details.put("allBranches", invitation.isAllBranches());
        details.put("branchIds", invitation.getBranchIds().stream().map(UUID::toString).toList());
        details.put("expiresAt", invitation.getExpiresAt().toString());
        return details;
    }

    private void notifyAfterCommit(IssuedInvitation issued) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    notifier.invitationIssued(issued);
                } catch (RuntimeException ex) {
                    // Only the type: a message could contain the link (NFR-008).
                    log.warn("Invitation notifier failed for invitation {}: {}", issued.invitationId(),
                        ex.getClass().getName());
                }
            }
        });
    }

    /** At least one branch id, no duplicates (400 {@code VALIDATION_FAILED}). */
    private static List<UUID> requireBranchList(List<UUID> branchIds) {
        if (branchIds == null || branchIds.isEmpty()) {
            throw ValidationFailedException.of("branchIds", "must contain at least one branch when allBranches is false");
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

    private static StatusFilter parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return StatusFilter.ALL;
        }
        try {
            StatusFilter filter = StatusFilter.valueOf(status.trim().toUpperCase(Locale.ROOT));
            return filter == StatusFilter.ALL ? null : filter;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String jsonArray(java.util.Collection<UUID> ids) {
        return ids.stream().map(id -> "\"" + id + "\"").collect(Collectors.joining(",", "[", "]"));
    }

    /** Microseconds, like {@code timestamptz}, so returned instants equal the stored ones. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
