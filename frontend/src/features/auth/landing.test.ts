import { describe, expect, it } from "vitest";

import {
  afterPasswordChange,
  changePasswordHref,
  forcedPasswordRedirect,
  landingFor,
  loginNotice,
  safeNext,
} from "./landing";
import type { Me, Membership } from "./types";

const membership = (tenantId: string): Membership => ({
  tenantId,
  tenantName: `Tenant ${tenantId}`,
  tenantSlug: tenantId,
  tenantStatus: "ACTIVE",
  role: "OWNER",
  allBranches: true,
  branchIds: [],
});

const me = (overrides: Partial<Me>): Me => ({
  id: "u1",
  email: "owner@example.lk",
  fullName: "Owner",
  platformRole: "NONE",
  mustChangePassword: false,
  memberships: [],
  ...overrides,
});

describe("landingFor (issue #17)", () => {
  it("sends a SUPER_ADMIN to /admin", () => {
    expect(landingFor(me({ platformRole: "SUPER_ADMIN", memberships: [membership("a")] }))).toEqual({
      kind: "redirect",
      href: "/admin",
    });
  });

  it("sends a user with one membership to that tenant", () => {
    expect(landingFor(me({ memberships: [membership("a")] }))).toEqual({ kind: "redirect", href: "/t/a" });
  });

  it("asks a user with several memberships to choose (FR-070)", () => {
    expect(landingFor(me({ memberships: [membership("a"), membership("b")] }))).toEqual({
      kind: "choose-tenant",
    });
  });

  it("shows no-access for a user without memberships", () => {
    expect(landingFor(me({}))).toEqual({ kind: "no-access" });
  });
});

describe("safeNext", () => {
  it.each(["/t/abc", "/t/abc/branches?x=1", "/admin"])("accepts %s", (path) => {
    expect(safeNext(path)).toBe(path);
  });

  it.each([null, "", "https://evil.example", "//evil.example", "/\\evil.example", "/login", "/register?x", "t/abc"])(
    "rejects %s",
    (path) => {
      expect(safeNext(path)).toBeNull();
    },
  );
});

describe("safeNext for the account and link pages", () => {
  it.each(["/invitations/abc_DEF-1", "/reset-password/abc_DEF-1", "/account/password", "/account/password?next=%2Ft%2Fa"])(
    "accepts %s",
    (path) => {
      expect(safeNext(path)).toBe(path);
    },
  );
});

describe("changePasswordHref (FR-071)", () => {
  it("carries a safe next page", () => {
    expect(changePasswordHref("/t/a/branches?x=1")).toBe("/account/password?next=%2Ft%2Fa%2Fbranches%3Fx%3D1");
  });

  it.each([null, "https://evil.example", "/login", "/account/password", "/account/password?next=%2Ft%2Fa"])(
    "drops %s",
    (next) => {
      expect(changePasswordHref(next)).toBe("/account/password");
    },
  );
});

describe("forcedPasswordRedirect (FR-071)", () => {
  const flagged = me({ mustChangePassword: true, memberships: [membership("a")] });

  it("holds a flagged user on every tenant page", () => {
    expect(forcedPasswordRedirect(flagged, "/t/a")).toBe("/account/password?next=%2Ft%2Fa");
    expect(forcedPasswordRedirect(flagged, "/t/a/branches?x=1")).toBe(
      "/account/password?next=%2Ft%2Fa%2Fbranches%3Fx%3D1",
    );
  });

  it("lets a flagged user stay on the change page and the public link pages", () => {
    expect(forcedPasswordRedirect(flagged, "/account/password")).toBeNull();
    expect(forcedPasswordRedirect(flagged, "/account/password?next=%2Ft%2Fa")).toBeNull();
    expect(forcedPasswordRedirect(flagged, "/invitations/tok")).toBeNull();
    expect(forcedPasswordRedirect(flagged, "/reset-password/tok?x=1")).toBeNull();
  });

  it("never redirects a user who is not flagged, or nobody", () => {
    expect(forcedPasswordRedirect(me({ memberships: [membership("a")] }), "/t/a")).toBeNull();
    expect(forcedPasswordRedirect(null, "/t/a")).toBeNull();
  });
});

describe("afterPasswordChange (FR-071)", () => {
  it("goes to the safe next page", () => {
    expect(afterPasswordChange(me({ memberships: [membership("a")] }), "/t/a/branches")).toBe("/t/a/branches");
  });

  it("falls back to the landing for a missing, unsafe or looping next", () => {
    const one = me({ memberships: [membership("a")] });
    expect(afterPasswordChange(one, null)).toBe("/t/a");
    expect(afterPasswordChange(one, "//evil.example")).toBe("/t/a");
    expect(afterPasswordChange(one, "/account/password")).toBe("/t/a");
  });

  it("sends users who must choose a workspace, or have none, to /login", () => {
    expect(afterPasswordChange(me({ memberships: [membership("a"), membership("b")] }), null)).toBe("/login");
    expect(afterPasswordChange(me({}), null)).toBe("/login");
  });
});

describe("loginNotice", () => {
  it("shows the known notices", () => {
    expect(loginNotice("password-reset")).toBe("Your password was updated. Log in with your new password.");
    expect(loginNotice("joined")).toBe("You've joined. Log in to continue.");
  });

  it.each([null, undefined, "", "unknown", "toString", "__proto__"])("shows nothing for %s", (value) => {
    expect(loginNotice(value)).toBeNull();
  });
});
