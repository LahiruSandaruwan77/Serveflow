import type { StatusTone } from "@/components/ui/StatusPill";

import type { InvitationStatus, MemberStatus } from "./types";

/* How staff data reads on screen. Pure, for tests. */

/** Chips ported from design/demo-ui `BadgeLibrary` → "Invitation". */
const INVITATION_CHIPS: Record<InvitationStatus, { label: string; tone: StatusTone }> = {
  PENDING: { label: "Pending", tone: "warning" },
  ACCEPTED: { label: "Accepted", tone: "success" },
  REVOKED: { label: "Revoked", tone: "error" },
  EXPIRED: { label: "Expired", tone: "neutral" },
};

export const invitationChip = (status: InvitationStatus) => INVITATION_CHIPS[status];

/** `BadgeLibrary` → "General": ACTIVE success, INACTIVE neutral. */
export const memberChip = (status: MemberStatus): { label: string; tone: StatusTone } =>
  status === "ACTIVE" ? { label: "Active", tone: "success" } : { label: "Inactive", tone: "neutral" };

/**
 * "All branches", or the branch names: "Colombo, Kandy", "Colombo, Kandy +2". An id missing from
 * `names` (a branch the viewer can't see) counts in the "+n".
 */
export function branchSummary(
  allBranches: boolean,
  branchIds: readonly string[],
  names: ReadonlyMap<string, string>,
  max = 2,
): string {
  if (allBranches) return "All branches";
  if (branchIds.length === 0) return "No branches";
  const known = branchIds.map((id) => names.get(id)).filter((n): n is string => Boolean(n));
  const shown = known.slice(0, max);
  const more = branchIds.length - shown.length;
  if (shown.length === 0) return more === 1 ? "1 branch" : `${more} branches`;
  return more > 0 ? `${shown.join(", ")} +${more}` : shown.join(", ");
}

/**
 * The date that matters for an invitation's status: when it expires (Pending), expired (Expired)
 * or was accepted (Accepted). Revoked shows none.
 */
export function invitationDate(
  invitation: { status: InvitationStatus; expiresAt: string; acceptedAt: string | null },
  format: (iso: string) => string,
): string {
  switch (invitation.status) {
    case "PENDING":
      return `Expires ${format(invitation.expiresAt)}`;
    case "EXPIRED":
      return `Expired ${format(invitation.expiresAt)}`;
    case "ACCEPTED":
      return invitation.acceptedAt ? `Accepted ${format(invitation.acceptedAt)}` : "Accepted";
    case "REVOKED":
      return "—";
  }
}
