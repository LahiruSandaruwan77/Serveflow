import { describe, expect, it } from "vitest";

import type { TenantRole } from "@/features/auth/types";

import { BOTTOM_NAV_SLOTS, bottomNavFor, navFor, pageTitle } from "./navigation";

const ROLES: TenantRole[] = ["OWNER", "MANAGER", "CASHIER", "KITCHEN_STAFF"];
const working = (role: TenantRole) =>
  navFor(role)
    .flatMap((g) => g.items)
    .filter((i) => i.path !== undefined)
    .map((i) => [i.label, i.path]);

describe("bottomNavFor", () => {
  it("lists only working pages, in the role's priority order", () => {
    expect(bottomNavFor("OWNER").map((i) => i.label)).toEqual(["Dashboard", "Branches", "Staff"]);
    expect(bottomNavFor("MANAGER").map((i) => i.label)).toEqual(["Dashboard", "Branches", "Staff"]);
    expect(bottomNavFor("CASHIER").map((i) => i.label)).toEqual(["Dashboard", "Branches"]);
  });

  it("never exceeds the slot count", () => {
    for (const role of ["OWNER", "MANAGER", "CASHIER", "KITCHEN_STAFF"] as const) {
      expect(bottomNavFor(role).length).toBeLessThanOrEqual(BOTTOM_NAV_SLOTS);
      expect(bottomNavFor(role).every((i) => i.path !== undefined)).toBe(true);
    }
  });

  it("keeps every bottom item reachable from the full navigation", () => {
    const all = navFor("MANAGER").flatMap((g) => g.items);
    for (const item of bottomNavFor("MANAGER")) expect(all).toContain(item);
  });
});

describe("settings navigation by role (FR-011, FR-072, SRS 2.5)", () => {
  it("gives the OWNER Settings and Restaurants as working pages", () => {
    expect(working("OWNER")).toEqual(
      expect.arrayContaining([
        ["Settings", "/settings"],
        ["Restaurants", "/restaurants"],
      ]),
    );
  });

  it.each(["MANAGER", "CASHIER", "KITCHEN_STAFF"] as const)("shows %s neither Settings nor Restaurants", (role) => {
    const labels = navFor(role).flatMap((g) => g.items.map((i) => i.label));
    expect(labels).not.toContain("Settings");
    expect(labels).not.toContain("Restaurants");
  });

  it("lets OWNER and MANAGER reach branch settings through Branches", () => {
    for (const role of ["OWNER", "MANAGER"] as const) expect(working(role)).toContainEqual(["Branches", "/branches"]);
  });

  it("keeps Settings and Restaurants in the drawer, not the bottom bar", () => {
    for (const role of ROLES) {
      const labels = bottomNavFor(role).map((i) => i.label);
      expect(labels).not.toContain("Settings");
      expect(labels).not.toContain("Restaurants");
    }
  });
});

describe("pageTitle", () => {
  it.each([
    ["", "Dashboard"],
    ["/branches", "Branches"],
    ["/branches/b1", "Branch settings"],
    ["/restaurants", "Restaurants"],
    ["/settings", "Business settings"],
    ["/staff", "Staff"],
    ["/unknown", "Serveflow"],
  ])("titles %s as %s", (path, title) => {
    expect(pageTitle(path)).toBe(title);
  });
});

describe("staff navigation by role (FR-015–FR-018, SRS 2.5)", () => {
  it.each(["OWNER", "MANAGER"] as const)("gives %s the Staff page", (role) => {
    expect(working(role)).toContainEqual(["Staff", "/staff"]);
  });

  it.each(["CASHIER", "KITCHEN_STAFF"] as const)("shows %s no Staff entry", (role) => {
    const labels = navFor(role).flatMap((g) => g.items.map((i) => i.label));
    expect(labels).not.toContain("Staff");
    expect(bottomNavFor(role).map((i) => i.label)).not.toContain("Staff");
  });
});
