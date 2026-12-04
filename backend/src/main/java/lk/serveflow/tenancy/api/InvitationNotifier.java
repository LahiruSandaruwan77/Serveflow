package lk.serveflow.tenancy.api;

/**
 * Delivers a new staff invitation to the invitee, e.g. by email (FR-074, SRS 5.5). Called after the
 * issuing transaction commits, once per issued or resent invitation. Until email delivery is
 * configured (decision D8) the default implementation only logs that an invitation was issued, and
 * the inviter shares the link from the API response.
 *
 * <p>An implementation must not throw for delivery problems it can handle itself; any exception is
 * logged (without the link) and never fails the inviter's request. It must never log the link.
 */
public interface InvitationNotifier {

    void invitationIssued(IssuedInvitation invitation);
}
