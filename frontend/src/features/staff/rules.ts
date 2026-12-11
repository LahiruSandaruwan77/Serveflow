import type { Membership, TenantRole } from "@/features/auth/types";
import type { Branch } from "@/features/branches/api";

import type { Member } from "./types";

/*
 * What the signed-in user may offer on the staff page, mirroring SRS 2.5 ("Invite/manage OWNER or
 * MANAGER": OWNER only; "Invite/manage CASHIER, KITCHEN_STAFF": OWNER, and MANAGER within their
 * branches). The backend is the authority and checks everything again; this only shapes the forms
 * so people aren't offered choices that would be refused.
 */

/** The parts of the caller's membership the rules need. */
export type Actor = Pick<Membership, "role" | "allBranches" | "branchIds">;

export const ALL_ROLES: readonly TenantRole[] = ["OWNER", "MANAGER", "CASHIER", "KITCHEN_STAFF"];
const MANAGER_ROLES: readonly TenantRole[] = ["CASHIER", "KITCHEN_STAFF"];

export const canManageStaff = (role: TenantRole) => role === "OWNER" || role === "MANAGER";

/** Roles the actor may give, in an invitation or a member change. */
export function assignableRoles(actor: Actor): TenantRole[] {
  if (actor.role === "OWNER") return [...ALL_ROLES];
  if (actor.role === "MANAGER") return [...MANAGER_ROLES];
  return [];
}

/** An OWNER always has every branch: the server sets it, the form shows it. */
export const roleHasAllBranches = (role: TenantRole) => role === "OWNER";

/** Whether the actor may give access to all branches (a MANAGER only if they have it). */
export function canOfferAllBranches(actor: Actor): boolean {
  if (actor.role === "OWNER") return true;
  if (actor.role === "MANAGER") return actor.allBranches;
  return false;
}

/** Whether the actor's own access covers `branchId`. */
export function actorCoversBranch(actor: Actor, branchId: string): boolean {
  if (actor.role === "OWNER" || actor.allBranches) return true;
  return actor.branchIds.includes(branchId);
}

/**
 * Branches the actor may assign: active branches (the server refuses inactive ones with
 * `BRANCH_NOT_FOUND`) within the actor's own access.
 */
export function assignableBranches(actor: Actor, branches: readonly Branch[]): Branch[] {
  if (!canManageStaff(actor.role)) return [];
  return branches.filter((b) => b.status === "ACTIVE" && actorCoversBranch(actor, b.id));
}

/**
 * Whether the actor may change `member` (or create a reset link for them). Nobody acts on their
 * own membership (`CANNOT_MODIFY_SELF`). A MANAGER may act only on CASHIER and KITCHEN_STAFF
 * members whose branches all lie within their own (`MEMBER_OUT_OF_SCOPE`); the server already
 * leaves the others out of a manager's list.
 */
export function canManageMember(actor: Actor, member: Member, myUserId: string): boolean {
  if (member.userId === myUserId) return false;
  if (actor.role === "OWNER") return true;
  if (actor.role !== "MANAGER") return false;
  if (!MANAGER_ROLES.includes(member.role)) return false;
  if (member.allBranches) return actor.allBranches;
  return member.branchIds.every((id) => actorCoversBranch(actor, id));
}
