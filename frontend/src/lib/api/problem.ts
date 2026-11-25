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
  INTERNAL_ERROR: "Something went wrong on our side. Try again in a moment.",
};

const NETWORK_MESSAGE = "Can't reach Serveflow. Check your connection and try again.";

/** A friendly sentence for any error thrown by `api()` (or a network failure). */
export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.code === "TOO_MANY_ATTEMPTS") return tooManyAttemptsMessage(error.retryAfter);
    return (error.code && messages[error.code]) || error.problem.detail || messages.INTERNAL_ERROR;
  }
  return NETWORK_MESSAGE;
}

/** "Try again in 14 minutes." from a Retry-After value in seconds. */
export function tooManyAttemptsMessage(retryAfterSeconds?: number): string {
  if (!retryAfterSeconds || retryAfterSeconds <= 0) {
    return "Too many sign-in attempts. Wait a few minutes, then try again.";
  }
  const minutes = Math.ceil(retryAfterSeconds / 60);
  const wait = minutes <= 1 ? "about a minute" : `${minutes} minutes`;
  return `Too many sign-in attempts. Try again in ${wait}.`;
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
