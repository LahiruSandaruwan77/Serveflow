import { describe, expect, it } from "vitest";

import type { Branch } from "@/features/branches/api";

import {
  assignableBranches,
  assignableRoles,
  canManageMember,
  canManageStaff,
  canOfferAllBranches,
  roleHasAllBranches,
  type Actor,
} from "./rules";
import type { Member } from "./types";

const owner: Actor = { role: "OWNER", allBranches: true, branchIds: [] };
const managerAll: Actor = { role: "MANAGER", allBranches: true, branchIds: [] };
const managerA: Actor = { role: "MANAGER", allBranches: false, branchIds: ["a"] };
const managerAB: Actor = { role: "MANAGER", allBranches: false, branchIds: ["a", "b"] };
const cashier: Actor = { role: "CASHIER", allBranches: false, branchIds: ["a"] };
const kitchen: Actor = { role: "KITCHEN_STAFF", allBranches: true, branchIds: [] };

const branch = (id: string, status: Branch["status"] = "ACTIVE"): Branch => ({
  id,
  restaurantId: "r",
  name: id.toUpperCase(),
  code: id.toUpperCase(),
  address: null,
  phone: null,
  email: null,
  timezone: "Asia/Colombo",
  serviceChargeRate: 0,
  taxRate: 0,
  qrOrderingEnabled: false,
  qrAutoAccept: false,
  status,
});
const branches = [branch("a"), branch("b"), branch("c"), branch("closed", "INACTIVE")];

const member = (overrides: Partial<Member>): Member => ({
  membershipId: "m1",
  userId: "u-other",
  fullName: "Nimal Perera",
  email: "nimal@foodhub.lk",
  phone: null,
  role: "CASHIER",
  allBranches: false,
  branchIds: ["a"],
  status: "ACTIVE",
  lastLoginAt: null,
  ...overrides,
});

describe("canManageStaff", () => {
  it("lets OWNER and MANAGER open the staff page only", () => {
    expect(canManageStaff("OWNER")).toBe(true);
    expect(canManageStaff("MANAGER")).toBe(true);
    expect(canManageStaff("CASHIER")).toBe(false);
    expect(canManageStaff("KITCHEN_STAFF")).toBe(false);
  });
});

describe("assignableRoles (SRS 2.5)", () => {
  it("lets an OWNER give every role", () => {
    expect(assignableRoles(owner)).toEqual(["OWNER", "MANAGER", "CASHIER", "KITCHEN_STAFF"]);
  });

  it.each([managerAll, managerA])("lets a MANAGER give only CASHIER and KITCHEN_STAFF", (actor) => {
    expect(assignableRoles(actor)).toEqual(["CASHIER", "KITCHEN_STAFF"]);
  });

  it.each([cashier, kitchen])("lets other roles give nothing", (actor) => {
    expect(assignableRoles(actor)).toEqual([]);
  });

  it("gives an OWNER every branch", () => {
    expect(roleHasAllBranches("OWNER")).toBe(true);
    expect(roleHasAllBranches("MANAGER")).toBe(false);
  });
});

describe("canOfferAllBranches", () => {
  it("allows it for an OWNER and a MANAGER with all branches", () => {
    expect(canOfferAllBranches(owner)).toBe(true);
    expect(canOfferAllBranches(managerAll)).toBe(true);
  });

  it("refuses it for a MANAGER without all branches, and for other roles", () => {
    expect(canOfferAllBranches(managerA)).toBe(false);
    expect(canOfferAllBranches(cashier)).toBe(false);
    expect(canOfferAllBranches(kitchen)).toBe(false);
  });
});

describe("assignableBranches", () => {
  const ids = (actor: Actor) => assignableBranches(actor, branches).map((b) => b.id);

  it("offers an OWNER every active branch", () => {
    expect(ids(owner)).toEqual(["a", "b", "c"]);
  });

  it("offers a MANAGER with all branches every active branch", () => {
    expect(ids(managerAll)).toEqual(["a", "b", "c"]);
  });

  it("offers a MANAGER without all branches only their own active branches", () => {
    expect(ids(managerA)).toEqual(["a"]);
    expect(ids(managerAB)).toEqual(["a", "b"]);
    expect(ids({ ...managerA, branchIds: ["a", "closed"] })).toEqual(["a"]);
  });

  it("offers other roles nothing", () => {
    expect(ids(cashier)).toEqual([]);
    expect(ids(kitchen)).toEqual([]);
  });
});

describe("canManageMember", () => {
  const me = "u-me";

  it("never lets anyone change their own membership", () => {
    for (const actor of [owner, managerAll, managerA]) {
      expect(canManageMember(actor, member({ userId: me }), me)).toBe(false);
    }
  });

  it("lets an OWNER change every other member", () => {
    for (const role of ["OWNER", "MANAGER", "CASHIER", "KITCHEN_STAFF"] as const) {
      expect(canManageMember(owner, member({ role, allBranches: true, branchIds: [] }), me)).toBe(true);
    }
  });

  it("never lets a MANAGER change an OWNER or a MANAGER", () => {
    expect(canManageMember(managerAll, member({ role: "OWNER", allBranches: true, branchIds: [] }), me)).toBe(false);
    expect(canManageMember(managerAll, member({ role: "MANAGER" }), me)).toBe(false);
  });

  it("lets a MANAGER change cashiers and kitchen staff inside their branches", () => {
    expect(canManageMember(managerA, member({ role: "CASHIER", branchIds: ["a"] }), me)).toBe(true);
    expect(canManageMember(managerAB, member({ role: "KITCHEN_STAFF", branchIds: ["a", "b"] }), me)).toBe(true);
    expect(canManageMember(managerAll, member({ branchIds: ["c"] }), me)).toBe(true);
  });

  it("refuses a member with a branch outside the manager's own", () => {
    expect(canManageMember(managerA, member({ branchIds: ["a", "b"] }), me)).toBe(false);
  });

  it("refuses an all-branches member unless the manager has all branches", () => {
    const everywhere = member({ allBranches: true, branchIds: [] });
    expect(canManageMember(managerA, everywhere, me)).toBe(false);
    expect(canManageMember(managerAll, everywhere, me)).toBe(true);
  });

  it.each([cashier, kitchen])("lets other roles change nobody", (actor) => {
    expect(canManageMember(actor, member({}), me)).toBe(false);
  });
});
