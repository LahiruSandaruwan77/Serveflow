import { describe, expect, it } from "vitest";

import { BOTTOM_NAV_SLOTS, bottomNavFor, navFor } from "./navigation";

describe("bottomNavFor", () => {
  it("lists only working pages, in the role's priority order", () => {
    expect(bottomNavFor("OWNER").map((i) => i.label)).toEqual(["Dashboard", "Branches"]);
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
