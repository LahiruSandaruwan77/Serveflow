import type { TenantRole } from "@/features/auth/types";
import type { Branch } from "@/features/branches/api";

import { assignableRoles, canOfferAllBranches, roleHasAllBranches, type Actor } from "./rules";
import type { IssueInvitationRequest } from "./types";

/* The invite sheet (FR-074, UC-10): defaults, the request body and the client checks. */

export type InviteForm = { email: string; role: TenantRole; allBranches: boolean; branchIds: string[] };
export type InviteErrors = Partial<Record<"email" | "role" | "branchIds", string>>;

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** Cashier first (the most common invite); a single branch on offer is pre-selected. */
export function defaultInvite(actor: Actor, branches: readonly Branch[]): InviteForm {
  const roles = assignableRoles(actor);
  return {
    email: "",
    role: roles.includes("CASHIER") ? "CASHIER" : (roles[0] ?? "CASHIER"),
    allBranches: false,
    branchIds: branches.length === 1 ? [branches[0].id] : [],
  };
}

/** The POST body. An OWNER invitation, or one for all branches, carries no branch ids. */
export function inviteBody(form: InviteForm): IssueInvitationRequest {
  const email = form.email.trim();
  if (roleHasAllBranches(form.role) || form.allBranches) return { email, role: form.role, allBranches: true };
  return { email, role: form.role, allBranches: false, branchIds: [...form.branchIds] };
}

export function validateInvite(form: InviteForm, actor: Actor): InviteErrors {
  const errors: InviteErrors = {};
  const email = form.email.trim();
  if (!email) errors.email = "Enter the person's email address.";
  else if (!EMAIL.test(email) || email.length > 254) errors.email = "Enter an email like name@restaurant.lk.";
  if (!assignableRoles(actor).includes(form.role)) errors.role = "Choose a role.";
  if (form.allBranches && !roleHasAllBranches(form.role) && !canOfferAllBranches(actor)) {
    errors.branchIds = "You can give access only to your own branches.";
  } else if (!roleHasAllBranches(form.role) && !form.allBranches && form.branchIds.length === 0) {
    errors.branchIds = "Choose at least one branch, or give access to all branches.";
  }
  return errors;
}
