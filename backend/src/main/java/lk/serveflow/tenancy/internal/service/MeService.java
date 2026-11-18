package lk.serveflow.tenancy.internal.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import lk.serveflow.identity.api.AccountInactiveException;
import lk.serveflow.identity.api.UserAccounts;
import lk.serveflow.identity.api.UserSummary;
import lk.serveflow.shared.exception.ServeflowException;
import lk.serveflow.shared.web.ProblemDetailsAuthenticationEntryPoint;
import lk.serveflow.tenancy.internal.dto.MeResponse;
import lk.serveflow.tenancy.internal.model.BranchMembership;
import lk.serveflow.tenancy.internal.model.MembershipStatus;
import lk.serveflow.tenancy.internal.repository.BranchMembershipRepository;
import lk.serveflow.tenancy.internal.repository.MembershipWithTenant;
import lk.serveflow.tenancy.internal.repository.TenantMembershipRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The current user and the tenants they can work in (FR-070). The user comes from the identity
 * module's API; memberships from this module. Only ACTIVE memberships are listed (FR-008), but
 * tenants of any status are, so a SUSPENDED tenant shows up with its status.
 */
@Service
public class MeService {

    private final UserAccounts userAccounts;
    private final TenantMembershipRepository memberships;
    private final BranchMembershipRepository branchMemberships;

    MeService(UserAccounts userAccounts, TenantMembershipRepository memberships,
              BranchMembershipRepository branchMemberships) {
        this.userAccounts = userAccounts;
        this.memberships = memberships;
        this.branchMemberships = branchMemberships;
    }

    /**
     * @throws ServeflowException       401 {@code UNAUTHORIZED} if the token's user does not exist
     * @throws AccountInactiveException if the user has been deactivated since the token was issued
     */
    @Transactional(readOnly = true)
    public MeResponse me(UUID userId) {
        UserSummary user = userAccounts.findUser(userId).orElseThrow(() -> new ServeflowException(
            HttpStatus.UNAUTHORIZED, ProblemDetailsAuthenticationEntryPoint.CODE, "Authentication is required."));
        if (!user.isActive()) {
            throw new AccountInactiveException();
        }

        List<MembershipWithTenant> active = memberships.findWithTenantByUserIdAndStatus(userId, MembershipStatus.ACTIVE);
        Map<UUID, List<UUID>> branchIdsByMembership = branchIdsOf(active);

        List<MeResponse.Membership> result = active.stream()
            .map(m -> new MeResponse.Membership(m.tenantId(), m.tenantName(), m.tenantSlug(), m.tenantStatus(),
                m.role(), m.allBranches(),
                m.allBranches() ? List.of() : branchIdsByMembership.getOrDefault(m.membershipId(), List.of())))
            .toList();

        return new MeResponse(user.id(), user.email(), user.fullName(), user.platformRole(),
            user.mustChangePassword(), result);
    }

    /**
     * One query for every restricted membership's branches. Ids are sorted by their text form (the
     * same order as PostgreSQL's {@code uuid}), not {@link UUID#compareTo}, which compares signed
     * longs and would look random to a client.
     */
    private Map<UUID, List<UUID>> branchIdsOf(List<MembershipWithTenant> active) {
        List<MembershipWithTenant> restricted = active.stream().filter(m -> !m.allBranches()).toList();
        if (restricted.isEmpty()) {
            return Map.of();
        }
        Set<UUID> tenantIds = restricted.stream().map(MembershipWithTenant::tenantId).collect(Collectors.toSet());
        Set<UUID> membershipIds = restricted.stream().map(MembershipWithTenant::membershipId).collect(Collectors.toSet());
        return branchMemberships.findAllByTenantIdInAndMembershipIdIn(tenantIds, membershipIds).stream()
            .collect(Collectors.groupingBy(BranchMembership::getMembershipId,
                Collectors.collectingAndThen(Collectors.mapping(BranchMembership::getBranchId, Collectors.toList()),
                    ids -> ids.stream().sorted(Comparator.comparing(UUID::toString)).toList())));
    }
}
