package lk.serveflow.tenancy.internal.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** Effective status and invariants of {@link UserInvitation} (BR-036, BR-004, issue #31). */
class UserInvitationTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final UUID BRANCH = UUID.randomUUID();

    private static UserInvitation invitation(MembershipRole role, boolean allBranches) {
        return new UserInvitation(UUID.randomUUID(), " Kamal@Example.LK ", role, allBranches, List.of(BRANCH), "hash",
            UUID.randomUUID(), NOW, NOW.plusSeconds(60));
    }

    @Test
    void pendingPastExpiryIsExpiredEverywhere_BR036() {
        UserInvitation invitation = invitation(MembershipRole.CASHIER, false);
        assertThat(invitation.effectiveStatus(NOW)).isEqualTo(InvitationStatus.PENDING);
        assertThat(invitation.isUsableAt(NOW.plusSeconds(59))).isTrue();
        assertThat(invitation.effectiveStatus(NOW.plusSeconds(60))).isEqualTo(InvitationStatus.EXPIRED);
        assertThat(invitation.isUsableAt(NOW.plusSeconds(60))).isFalse();
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
    }

    @Test
    void otherStatusesAreKeptAfterExpiry() {
        UserInvitation revoked = invitation(MembershipRole.CASHIER, false);
        revoked.setStatus(InvitationStatus.REVOKED);
        assertThat(revoked.effectiveStatus(NOW.plusSeconds(600))).isEqualTo(InvitationStatus.REVOKED);

        UserInvitation accepted = invitation(MembershipRole.CASHIER, false);
        accepted.accept(NOW);
        assertThat(accepted.getAcceptedAt()).isEqualTo(NOW);
        assertThat(accepted.effectiveStatus(NOW.plusSeconds(600))).isEqualTo(InvitationStatus.ACCEPTED);
    }

    @Test
    void emailIsNormalisedAndOwnersHaveAllBranches_BR004() {
        UserInvitation owner = invitation(MembershipRole.OWNER, false);
        assertThat(owner.getEmail()).isEqualTo("kamal@example.lk");
        assertThat(owner.isAllBranches()).isTrue();
        assertThat(owner.getBranchIds()).isEmpty();

        assertThat(invitation(MembershipRole.MANAGER, true).getBranchIds()).isEmpty();
        assertThat(invitation(MembershipRole.CASHIER, false).getBranchIds()).containsExactly(BRANCH);
    }
}
