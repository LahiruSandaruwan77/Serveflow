package lk.serveflow.tenancy.internal.service;

import static lk.serveflow.tenancy.internal.service.BranchValues.blankToNull;

import java.net.InetAddress;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lk.serveflow.audit.api.AuditEvent;
import lk.serveflow.audit.api.AuditLog;
import lk.serveflow.identity.api.AccountInactiveException;
import lk.serveflow.identity.api.EmailTakenException;
import lk.serveflow.identity.api.NewUser;
import lk.serveflow.identity.api.UserAccounts;
import lk.serveflow.identity.api.UserSummary;
import lk.serveflow.shared.Emails;
import lk.serveflow.shared.exception.ServeflowException;
import lk.serveflow.shared.exception.ValidationFailedException;
import lk.serveflow.tenancy.internal.dto.AcceptInvitationRequest;
import lk.serveflow.tenancy.internal.dto.AcceptInvitationResponse;
import lk.serveflow.tenancy.internal.dto.InvitationPreviewResponse;
import lk.serveflow.tenancy.internal.exception.AccountExistsLoginRequiredException;
import lk.serveflow.tenancy.internal.exception.AlreadyAMemberException;
import lk.serveflow.tenancy.internal.exception.BranchNoLongerActiveException;
import lk.serveflow.tenancy.internal.exception.InvitationEmailMismatchException;
import lk.serveflow.tenancy.internal.exception.InvitationExpiredException;
import lk.serveflow.tenancy.internal.exception.InvitationNotActiveException;
import lk.serveflow.tenancy.internal.exception.InvitationNotFoundException;
import lk.serveflow.tenancy.internal.exception.TenantSuspendedException;
import lk.serveflow.tenancy.internal.model.BranchMembership;
import lk.serveflow.tenancy.internal.model.BranchStatus;
import lk.serveflow.tenancy.internal.model.InvitationStatus;
import lk.serveflow.tenancy.internal.model.MembershipStatus;
import lk.serveflow.tenancy.internal.model.Tenant;
import lk.serveflow.tenancy.internal.model.TenantMembership;
import lk.serveflow.tenancy.internal.model.TenantStatus;
import lk.serveflow.tenancy.internal.model.UserInvitation;
import lk.serveflow.tenancy.internal.repository.BranchMembershipRepository;
import lk.serveflow.tenancy.internal.repository.BranchRepository;
import lk.serveflow.tenancy.internal.repository.TenantMembershipRepository;
import lk.serveflow.tenancy.internal.repository.TenantRepository;
import lk.serveflow.tenancy.internal.repository.UserInvitationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Staff invitations, invitee side: preview and accept (FR-074, BR-036, UC-10, D9). Public: the
 * link's token is the capability. Never logs anyone in.
 *
 * <p>Both look the invitation up by token hash. Unknown or malformed token: 404
 * {@code INVITATION_NOT_FOUND}. Not PENDING: 410 {@code INVITATION_NOT_ACTIVE}. Past expiry: 410
 * {@code INVITATION_EXPIRED}. Suspended tenant: 403 {@code TENANT_SUSPENDED}.
 *
 * <p><b>Accept commits before it fails.</b> An expired PENDING row is set EXPIRED and that update
 * must survive the 410, so the work runs in a {@link TransactionTemplate} that returns either the
 * result or the error, and the error is thrown after the commit (as in {@code AuthService}). Every
 * other error is decided before anything is written. The row lock serialises concurrent accepts of
 * one invitation: the second sees it ACCEPTED (410), so exactly one membership is created.
 */
@Service
public class InvitationRedemptionService {

    public static final String INVITATION_ACCEPTED = "INVITATION_ACCEPTED";
    public static final String MEMBERSHIP_CREATED = "MEMBERSHIP_CREATED";
    public static final String MEMBERSHIP_REACTIVATED = "MEMBERSHIP_REACTIVATED";
    static final String MEMBERSHIP_ENTITY_TYPE = "MEMBERSHIP";

    private static final String MALFORMED_REQUEST = "MALFORMED_REQUEST";

    /** The result of the accept transaction: exactly one of the two is set. */
    private record Outcome(AcceptInvitationResponse response, ServeflowException error) {
        static Outcome failed(ServeflowException error) {
            return new Outcome(null, error);
        }
    }

    private final UserInvitationRepository invitations;
    private final TenantRepository tenants;
    private final BranchRepository branches;
    private final TenantMembershipRepository memberships;
    private final BranchMembershipRepository branchMemberships;
    private final UserAccounts userAccounts;
    private final AuditLog auditLog;
    private final Validator validator;
    private final TransactionTemplate tx;
    private final Clock clock;

    InvitationRedemptionService(UserInvitationRepository invitations, TenantRepository tenants,
                                BranchRepository branches, TenantMembershipRepository memberships,
                                BranchMembershipRepository branchMemberships, UserAccounts userAccounts,
                                AuditLog auditLog, Validator validator, PlatformTransactionManager transactionManager,
                                Clock clock) {
        this.invitations = invitations;
        this.tenants = tenants;
        this.branches = branches;
        this.memberships = memberships;
        this.branchMemberships = branchMemberships;
        this.userAccounts = userAccounts;
        this.auditLog = auditLog;
        this.validator = validator;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    // ---------------------------------------------------------------- preview

    /**
     * What the invitee sees before joining. Writes nothing, so an expired PENDING row stays as it is
     * (it still reads as expired, BR-036), and the row is read without a lock.
     */
    @Transactional(readOnly = true)
    public InvitationPreviewResponse preview(String rawToken) {
        if (!InvitationTokens.isWellFormed(rawToken)) {
            throw new InvitationNotFoundException();
        }
        UserInvitation invitation = invitations.findByTokenHash(InvitationTokens.hash(rawToken))
            .orElseThrow(InvitationNotFoundException::new);
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new InvitationNotActiveException();
        }
        if (invitation.isExpiredAt(now())) {
            throw new InvitationExpiredException();
        }
        Tenant tenant = activeTenant(invitation.getTenantId());
        return new InvitationPreviewResponse(tenant.getName(), invitation.getEmail(), invitation.getRole(),
            userAccounts.emailExists(invitation.getEmail()), invitation.getExpiresAt());
    }

    // ----------------------------------------------------------------- accept

    /**
     * Accepts an invitation (BR-036 "Accept").
     *
     * <ul>
     *   <li>{@code callerUserId == null} (no access token): the email must not have an account (409
     *       {@code ACCOUNT_EXISTS_LOGIN_REQUIRED}); {@code body} is required and validated (400) and
     *       creates the user.</li>
     *   <li>Otherwise the caller's email must be the invitation's (403
     *       {@code INVITATION_EMAIL_MISMATCH}), the user ACTIVE (403 {@code ACCOUNT_INACTIVE}) and not
     *       already an ACTIVE member (409 {@code ALREADY_A_MEMBER}); {@code body} is ignored. An
     *       INACTIVE membership is reactivated with the invited role and branches (D9).</li>
     * </ul>
     *
     * Then every listed branch must still be active (422 {@code BRANCH_NO_LONGER_ACTIVE}). The
     * inviter's current authority is not re-checked.
     */
    public AcceptInvitationResponse accept(String rawToken, UUID callerUserId, AcceptInvitationRequest body,
                                           InetAddress clientIp) {
        if (!InvitationTokens.isWellFormed(rawToken)) {
            throw new InvitationNotFoundException();
        }
        String tokenHash = InvitationTokens.hash(rawToken);
        Outcome outcome;
        try {
            outcome = tx.execute(status -> acceptInTransaction(tokenHash, callerUserId, body, clientIp));
        } catch (EmailTakenException ex) {
            // An account for the email appeared after our check: everything was rolled back.
            throw new AccountExistsLoginRequiredException();
        }
        if (outcome.error() != null) {
            throw outcome.error();
        }
        return outcome.response();
    }

    private Outcome acceptInTransaction(String tokenHash, UUID callerUserId, AcceptInvitationRequest body,
                                        InetAddress clientIp) {
        Optional<UserInvitation> found = invitations.findForUpdateByTokenHash(tokenHash);
        if (found.isEmpty()) {
            return Outcome.failed(new InvitationNotFoundException());
        }
        UserInvitation invitation = found.get();
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            return Outcome.failed(new InvitationNotActiveException());
        }
        Instant now = now();
        if (invitation.isExpiredAt(now)) {
            invitation.setStatus(InvitationStatus.EXPIRED);   // committed with the 410; not audited
            return Outcome.failed(new InvitationExpiredException());
        }
        UUID tenantId = invitation.getTenantId();
        Tenant tenant = tenants.findById(tenantId).orElseThrow();
        if (tenant.getStatus() != TenantStatus.ACTIVE) {
            return Outcome.failed(new TenantSuspendedException());
        }

        UUID userId;
        Optional<TenantMembership> existing = Optional.empty();
        if (callerUserId == null) {
            if (userAccounts.emailExists(invitation.getEmail())) {
                return Outcome.failed(new AccountExistsLoginRequiredException());
            }
            ServeflowException invalid = validate(body);
            if (invalid != null) {
                return Outcome.failed(invalid);
            }
            if (!branchesStillActive(invitation)) {
                return Outcome.failed(new BranchNoLongerActiveException());
            }
            // Throws EmailTakenException if a concurrent request created the account (see accept()).
            UserSummary user = userAccounts.createUser(new NewUser(invitation.getEmail(), body.password(),
                body.fullName().trim(), blankToNull(body.phone())));
            userId = user.id();
        } else {
            Optional<UserSummary> caller = userAccounts.findUser(callerUserId);
            if (caller.isEmpty() || !invitation.getEmail().equals(Emails.normalize(caller.get().email()))) {
                return Outcome.failed(new InvitationEmailMismatchException());
            }
            if (!caller.get().isActive()) {
                return Outcome.failed(new AccountInactiveException());
            }
            userId = callerUserId;
            existing = memberships.findByTenantIdAndUserId(tenantId, userId);
            if (existing.isPresent() && existing.get().getStatus() == MembershipStatus.ACTIVE) {
                return Outcome.failed(new AlreadyAMemberException());
            }
            if (!branchesStillActive(invitation)) {
                return Outcome.failed(new BranchNoLongerActiveException());
            }
        }

        TenantMembership membership;
        String membershipAction;
        if (existing.isPresent()) {
            // D9: an INACTIVE membership is reactivated with the invited role and branches.
            membership = existing.get();
            membership.setRole(invitation.getRole());
            membership.setAllBranches(invitation.isAllBranches());
            membership.setStatus(MembershipStatus.ACTIVE);
            branchMemberships.deleteAllByTenantIdAndMembershipId(tenantId, membership.getId());
            membershipAction = MEMBERSHIP_REACTIVATED;
        } else {
            membership = memberships.save(new TenantMembership(tenantId, userId, invitation.getRole(),
                invitation.isAllBranches()));
            membershipAction = MEMBERSHIP_CREATED;
        }
        if (!membership.isAllBranches()) {
            for (UUID branchId : invitation.getBranchIds()) {
                branchMemberships.save(new BranchMembership(tenantId, membership.getId(), branchId));
            }
        }
        invitation.accept(now);

        Map<String, Object> invitationDetails = InvitationService.details(invitation);
        invitationDetails.put("userId", userId.toString());
        invitationDetails.put("membershipId", membership.getId().toString());
        auditLog.record(new AuditEvent(tenantId, userId, INVITATION_ACCEPTED, InvitationService.ENTITY_TYPE,
            invitation.getId(), invitationDetails, clientIp));
        Map<String, Object> membershipDetails = InvitationService.details(invitation);
        membershipDetails.put("userId", userId.toString());
        membershipDetails.put("membershipId", membership.getId().toString());
        auditLog.record(new AuditEvent(tenantId, userId, membershipAction, MEMBERSHIP_ENTITY_TYPE,
            membership.getId(), membershipDetails, clientIp));

        return new Outcome(new AcceptInvitationResponse(tenantId, tenant.getSlug()), null);
    }

    /** 400 for a missing or invalid new-account body, with the same {@code errors} as Bean Validation. */
    private ServeflowException validate(AcceptInvitationRequest body) {
        if (body == null) {
            return new ServeflowException(HttpStatus.BAD_REQUEST, MALFORMED_REQUEST,
                "The request body is missing or is not valid JSON.");
        }
        Set<ConstraintViolation<AcceptInvitationRequest>> violations = validator.validate(body);
        if (violations.isEmpty()) {
            return null;
        }
        Map<String, String> errors = new LinkedHashMap<>();
        violations.stream()
            .sorted(Comparator.comparing((ConstraintViolation<?> v) -> v.getPropertyPath().toString())
                .thenComparing(ConstraintViolation::getMessage))
            .forEach(v -> errors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
        return new ValidationFailedException(errors);
    }

    private boolean branchesStillActive(UserInvitation invitation) {
        if (invitation.isAllBranches()) {
            return true;
        }
        List<UUID> ids = invitation.getBranchIds();
        return branches.countByTenantIdAndIdInAndStatus(invitation.getTenantId(), ids, BranchStatus.ACTIVE)
            == ids.size();
    }

    private Tenant activeTenant(UUID tenantId) {
        Tenant tenant = tenants.findById(tenantId).orElseThrow();
        if (tenant.getStatus() != TenantStatus.ACTIVE) {
            throw new TenantSuspendedException();
        }
        return tenant;
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
