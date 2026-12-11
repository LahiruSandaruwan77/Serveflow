import { isPublicAuthPath } from "./publicPaths";
import type { Me } from "./types";

/**
 * Where a user goes after login (issue #17): SUPER_ADMIN → /admin; one membership → its
 * dashboard; several → the workspace picker; none → the "no restaurant access" screen.
 * Role-based landing for CASHIER and KITCHEN_STAFF (POS, kitchen) comes with M4/M5.
 */
export type Landing =
  | { kind: "redirect"; href: string }
  | { kind: "choose-tenant" }
  | { kind: "no-access" };

export function landingFor(me: Me): Landing {
  if (me.platformRole === "SUPER_ADMIN") return { kind: "redirect", href: "/admin" };
  if (me.memberships.length === 1) {
    return { kind: "redirect", href: `/t/${me.memberships[0].tenantId}` };
  }
  return me.memberships.length > 1 ? { kind: "choose-tenant" } : { kind: "no-access" };
}

/**
 * Only same-site relative paths are honoured for `?next=`, so a crafted link can't send the user
 * to another site after login (open redirect). Auth pages are ignored to avoid loops.
 */
export function safeNext(next: string | null | undefined): string | null {
  if (!next || !next.startsWith("/") || next.startsWith("//") || next.startsWith("/\\")) return null;
  if (/^\/(login|register)(\/|\?|$)/.test(next)) return null;
  return next;
}

/** The change-password page (FR-071). */
export const CHANGE_PASSWORD_PATH = "/account/password";

const isChangePasswordPath = (path: string) => /^\/account\/password(?:[/?#]|$)/.test(path);

/** `/account/password`, with `?next=` when `next` is a safe page other than this one. */
export function changePasswordHref(next: string | null | undefined): string {
  const target = safeNext(next);
  return target && !isChangePasswordPath(target)
    ? `${CHANGE_PASSWORD_PATH}?next=${encodeURIComponent(target)}`
    : CHANGE_PASSWORD_PATH;
}

/**
 * Forced password change (FR-071): where a user flagged `mustChangePassword` must go instead of
 * `path` (pathname plus search), or `null` when they may stay. The change page itself and the
 * public link pages are allowed; every other page is held until the password is changed.
 */
export function forcedPasswordRedirect(me: Me | null, path: string): string | null {
  if (!me?.mustChangePassword) return null;
  if (isChangePasswordPath(path) || isPublicAuthPath(path.split(/[?#]/, 1)[0])) return null;
  return changePasswordHref(path);
}

/**
 * Where to go after a password change: the safe `?next=` page (never the change page again),
 * else the user's landing. The workspace picker and the "no access" screen live on /login.
 */
export function afterPasswordChange(me: Me, next: string | null | undefined): string {
  const target = safeNext(next);
  if (target && !isChangePasswordPath(target)) return target;
  const landing = landingFor(me);
  return landing.kind === "redirect" ? landing.href : "/login";
}

/** Success banners on /login, chosen by `?notice=`. Unknown values show nothing. */
const LOGIN_NOTICES: Record<string, string> = {
  "password-reset": "Your password was updated. Log in with your new password.",
  joined: "You've joined. Log in to continue.",
};

export function loginNotice(notice: string | null | undefined): string | null {
  return (notice && Object.hasOwn(LOGIN_NOTICES, notice) && LOGIN_NOTICES[notice]) || null;
}
