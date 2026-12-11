import type { AuthStatus } from "@/features/auth/AuthProvider";
import type { Me } from "@/features/auth/types";
import type { IconName } from "@/components/ui/Icon";

import type { InvitationPreview } from "./types";

/*
 * Which part of the invitation page to show (FR-074, UC-10). Pure, so every combination of
 * invitation and session is tested without rendering.
 */

export type InvitationAuth =
  | { kind: "loading" }
  | { kind: "anonymous" }
  | { kind: "signed-in"; email: string };

/** The auth provider's state, reduced to what the invitation page needs. */
export function invitationAuth(status: AuthStatus, me: Me | null): InvitationAuth {
  if (status === "loading") return { kind: "loading" };
  if (status === "authenticated" && me) return { kind: "signed-in", email: me.email };
  // Signed out, never signed in, or the session couldn't be checked: act as a visitor.
  return { kind: "anonymous" };
}

export type InvitationStep =
  /** Session still being restored: show a skeleton, never a step that might be wrong. */
  | "loading"
  /** No account for the invited email yet: name, phone and password. */
  | "create-account"
  /** Signed in as the invited email: one button to join. */
  | "join"
  /** The email has an account but nobody is signed in: log in, then come back. */
  | "log-in-to-join"
  /** Signed in as someone else: log out first. */
  | "wrong-account";

/** Emails are compared like the server does: ignoring case and surrounding spaces. */
export const sameEmail = (a: string, b: string) => a.trim().toLowerCase() === b.trim().toLowerCase();

/**
 * @param loginRequired the server answered `ACCOUNT_EXISTS_LOGIN_REQUIRED` to a new-account
 *   accept (the account was created after the preview loaded)
 */
export function chooseInvitationStep(
  preview: Pick<InvitationPreview, "email" | "accountExists">,
  auth: InvitationAuth,
  loginRequired = false,
): InvitationStep {
  if (auth.kind === "loading") return "loading";
  if (auth.kind === "signed-in") return sameEmail(auth.email, preview.email) ? "join" : "wrong-account";
  return preview.accountExists || loginRequired ? "log-in-to-join" : "create-account";
}

/** What the page can offer next after an error that ends the invitation flow. */
export type InvitationAction = "dashboard" | "log-out" | null;

export interface InvitationProblem {
  title: string;
  icon: IconName;
  tone: "brand" | "warning" | "error";
  action: InvitationAction;
}

/**
 * Errors from the preview or accept that replace the page with an explanation. Other errors
 * (network, server, validation) stay on the form. `ACCOUNT_EXISTS_LOGIN_REQUIRED` is not an error
 * for the user: it switches to the "log in to join" step.
 */
const PROBLEMS: Record<string, InvitationProblem> = {
  INVITATION_NOT_FOUND: { title: "This link isn't valid", icon: "search", tone: "warning", action: null },
  INVITATION_NOT_ACTIVE: { title: "This invitation can't be used", icon: "lock", tone: "warning", action: null },
  INVITATION_EXPIRED: { title: "This invitation has expired", icon: "clock", tone: "warning", action: null },
  INVITATION_EMAIL_MISMATCH: {
    title: "This invitation is for another email",
    icon: "user",
    tone: "warning",
    action: "log-out",
  },
  ALREADY_A_MEMBER: { title: "You're already on this team", icon: "check", tone: "brand", action: "dashboard" },
  BRANCH_NO_LONGER_ACTIVE: { title: "A branch was closed", icon: "store", tone: "warning", action: null },
  TENANT_SUSPENDED: { title: "This business is suspended", icon: "lock", tone: "warning", action: null },
  ACCOUNT_INACTIVE: { title: "Your account is deactivated", icon: "shield", tone: "error", action: null },
};

export function invitationProblem(code: string | undefined): InvitationProblem | null {
  return (code && Object.hasOwn(PROBLEMS, code) && PROBLEMS[code]) || null;
}
