import { describe, expect, it } from "vitest";

import { landingFor, safeNext } from "./landing";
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
