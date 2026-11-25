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
