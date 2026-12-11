import { ApiError } from "./client";

/**
 * Turns a failed request into something a form can show (NFR-021). Messages are chosen by the
 * problem `code` (ADR-13); the server's `detail` is the fallback for codes the UI does not know.
 */

const messages: Record<string, string> = {
  INVALID_CREDENTIALS: "That email and password don't match. Check them and try again.",
  ACCOUNT_INACTIVE: "This account has been deactivated. Ask your restaurant owner or Serveflow support for help.",
  EMAIL_TAKEN: "An account with this email already exists. Log in instead, or use another email.",
  MALFORMED_REQUEST: "Something in the form couldn't be read. Refresh the page and try again.",
  VALIDATION_FAILED: "Some fields need attention. Check the highlighted fields.",
  UNAUTHORIZED: "Your session has ended. Log in again to continue.",
  INVALID_REFRESH_TOKEN: "Your session has ended. Log in again to continue.",
  FORBIDDEN: "Your role can't do this. Ask the restaurant owner if you need access.",
  TENANT_NOT_FOUND: "This restaurant doesn't exist, or you don't have access to it.",
  TENANT_SUSPENDED: "This restaurant account is suspended.",
  MEMBERSHIP_INACTIVE: "Your access to this restaurant has been deactivated.",
  BRANCH_NOT_FOUND: "This branch doesn't exist, or it belongs to another restaurant.",
  BRANCH_FORBIDDEN: "You aren't assigned to this branch.",
  RESTAURANT_NOT_FOUND: "That restaurant couldn't be found. Choose another one.",
  BRANCH_CODE_TAKEN: "Another branch already uses this code.",
  RESTAURANT_FORBIDDEN: "You aren't assigned to a branch of this restaurant.",
  // Business, restaurant and branch settings (FR-011–FR-013, FR-072, FR-073).
  CURRENCY_LOCKED: "Currency can't change once the restaurant has orders.",
  RESTAURANT_HAS_ACTIVE_BRANCHES: "Deactivate this restaurant's branches first.",
  BRANCH_HAS_OPEN_ORDERS: "This branch still has open orders. Finish or cancel open orders first.",
  BRANCH_FIELD_FORBIDDEN: "Managers can change only the service charge, tax and QR settings of a branch.",
  // Password change, forced change and reset links (FR-071, FR-075).
  CURRENT_PASSWORD_INCORRECT: "That isn't your current password. Check it and try again.",
  PASSWORD_UNCHANGED: "Choose a password that's different from your current one.",
  PASSWORD_CHANGE_REQUIRED: "Set your own password to continue. You're using a temporary one.",
  RESET_LINK_INVALID: "This link is no longer valid. Ask your manager for a new one.",
  // Invitations (FR-074, BR-036).
  INVITATION_NOT_FOUND: "This invitation link isn't valid. Check that you opened the whole link, or ask for a new one.",
  INVITATION_NOT_ACTIVE: "This invitation has already been used or cancelled. Ask the person who invited you for a new one.",
  INVITATION_EXPIRED: "This invitation has expired. Ask the person who invited you for a new one.",
  INVITATION_EMAIL_MISMATCH: "This invitation is for a different email address. Log out, then open the link again.",
  ACCOUNT_EXISTS_LOGIN_REQUIRED: "This email already has a Serveflow account. Log in to join.",
  ALREADY_A_MEMBER: "This person is already an active member of this business.",
  BRANCH_NO_LONGER_ACTIVE: "A branch in this invitation has been closed. Ask for a new invitation.",
  // Staff members and invitations, inviter side (FR-016–FR-019, FR-074, FR-075, SRS 2.5).
  LAST_OWNER: "A restaurant must keep at least one active owner.",
  CANNOT_MODIFY_SELF: "You can't change your own access. To change your password, use Change password.",
  MEMBER_OUT_OF_SCOPE: "You can't manage this person. Managers manage only cashiers and kitchen staff in their own branches.",
  ROLE_NOT_ALLOWED: "Managers can give only the Cashier and Kitchen staff roles.",
  BRANCH_ASSIGNMENT_REQUIRED: "Choose at least one branch, or give access to all branches.",
  USER_ACCOUNT_INACTIVE: "This person's Serveflow account is deactivated, so their access can't be turned back on here.",
  MEMBER_NOT_FOUND: "This team member couldn't be found. The list has been refreshed.",
  MEMBER_NOT_ACTIVE: "This person's access is deactivated. Reactivate them before creating a reset link.",
  USER_IN_MULTIPLE_TENANTS:
    "This person also belongs to another restaurant, so a reset link can't be created here. They can change their own password after logging in.",
  INVITATION_PENDING:
    "There is already a pending invitation for this email. Use Resend on the Invitations tab for a new link.",
  INVITATION_NOT_PENDING: "This invitation was already used, revoked or expired.",
  INVITATION_OUT_OF_SCOPE:
    "You can't change this invitation. Managers manage only invitations for cashiers and kitchen staff in their own branches.",
  INTERNAL_ERROR: "Something went wrong on our side. Try again in a moment.",
};

/**
 * Where the message is shown, for the few codes whose plain-words meaning depends on it. The
 * default wording fits every other screen.
 */
export type MessageContext = "sign-in" | "password-change" | "invitation-accept" | "staff";

const contextMessages: Partial<Record<MessageContext, Record<string, string>>> = {
  "invitation-accept": {
    ALREADY_A_MEMBER: "You're already a member of this business. Open your dashboard to continue.",
  },
  // The staff page: a branch or invitation named in a form or list, not in a link.
  staff: {
    ALREADY_A_MEMBER: "This person is already on your team.",
    BRANCH_NOT_FOUND: "A branch you chose was closed or no longer exists. The branch list has been refreshed.",
    INVITATION_NOT_FOUND: "This invitation no longer exists. The list has been refreshed.",
  },
};

const NETWORK_MESSAGE = "Can't reach Serveflow. Check your connection and try again.";

/** A friendly sentence for any error thrown by `api()` (or a network failure). */
export function errorMessage(error: unknown, context: MessageContext = "sign-in"): string {
  if (error instanceof ApiError) {
    if (error.code === "TOO_MANY_ATTEMPTS") return tooManyAttemptsMessage(error.retryAfter, context);
    return (error.code && messageForCode(error.code, context)) || error.problem.detail || messages.INTERNAL_ERROR;
  }
  return NETWORK_MESSAGE;
}

/** The plain-words message for a known `code` (e.g. to explain a state the page is in). */
export function messageForCode(code: string, context: MessageContext = "sign-in"): string | undefined {
  return contextMessages[context]?.[code] ?? messages[code];
}

/** "Try again in 14 minutes." from a Retry-After value in seconds. */
export function tooManyAttemptsMessage(
  retryAfterSeconds?: number,
  context: MessageContext = "sign-in",
): string {
  // Login and password change are limited separately (SRS 5.2), so each says what was counted.
  const what = context === "password-change" ? "Too many wrong passwords." : "Too many sign-in attempts.";
  if (!retryAfterSeconds || retryAfterSeconds <= 0) {
    return `${what} Wait a few minutes, then try again.`;
  }
  const minutes = Math.ceil(retryAfterSeconds / 60);
  const wait = minutes <= 1 ? "about a minute" : `${minutes} minutes`;
  return `${what} Try again in ${wait}.`;
}

/**
 * Field errors from a `VALIDATION_FAILED` problem, keyed by the server's field path
 * (e.g. `owner.email`). `rename` maps a server path to the form's field name; return
 * `undefined` to keep the path as it is.
 */
export function fieldErrors(
  error: unknown,
  rename: (path: string) => string | undefined = () => undefined,
): Record<string, string> {
  if (!(error instanceof ApiError) || !error.problem.errors) return {};
  const result: Record<string, string> = {};
  for (const [path, message] of Object.entries(error.problem.errors)) {
    const key = rename(path) ?? path;
    result[key] ??= capitalise(message);
  }
  return result;
}

const capitalise = (s: string) => (s ? s[0].toUpperCase() + s.slice(1) : s);
