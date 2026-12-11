import { describe, expect, it } from "vitest";

import type { Branch } from "@/features/branches/api";

import { defaultInvite, inviteBody, validateInvite } from "./inviteForm";
import type { Actor } from "./rules";

const owner: Actor = { role: "OWNER", allBranches: true, branchIds: [] };
const managerA: Actor = { role: "MANAGER", allBranches: false, branchIds: ["a"] };
const managerAll: Actor = { role: "MANAGER", allBranches: true, branchIds: [] };

const branch = { id: "a" } as Branch;

describe("defaultInvite", () => {
  it("starts with Cashier and pre-selects a single branch", () => {
    expect(defaultInvite(owner, [branch])).toEqual({ email: "", role: "CASHIER", allBranches: false, branchIds: ["a"] });
    expect(defaultInvite(managerA, [branch, { id: "b" } as Branch]).branchIds).toEqual([]);
  });
});

describe("inviteBody (FR-074)", () => {
  it("sends the chosen branches, trimmed email", () => {
    expect(inviteBody({ email: " kasun@foodhub.lk ", role: "CASHIER", allBranches: false, branchIds: ["a", "b"] })).toEqual({
      email: "kasun@foodhub.lk",
      role: "CASHIER",
      allBranches: false,
      branchIds: ["a", "b"],
    });
  });

  it("sends no branch ids for all branches or an OWNER", () => {
    expect(inviteBody({ email: "a@b.lk", role: "KITCHEN_STAFF", allBranches: true, branchIds: ["a"] })).toEqual({
      email: "a@b.lk",
      role: "KITCHEN_STAFF",
      allBranches: true,
    });
    expect(inviteBody({ email: "a@b.lk", role: "OWNER", allBranches: false, branchIds: ["a"] })).toEqual({
      email: "a@b.lk",
      role: "OWNER",
      allBranches: true,
    });
  });
});

describe("validateInvite", () => {
  const form = { email: "kasun@foodhub.lk", role: "CASHIER" as const, allBranches: false, branchIds: ["a"] };

  it("accepts a complete form", () => {
    expect(validateInvite(form, managerA)).toEqual({});
  });

  it("checks the email", () => {
    expect(validateInvite({ ...form, email: " " }, owner).email).toBeDefined();
    expect(validateInvite({ ...form, email: "kasun" }, owner).email).toBeDefined();
  });

  it("refuses a role the actor can't give", () => {
    expect(validateInvite({ ...form, role: "MANAGER" }, managerAll).role).toBeDefined();
    expect(validateInvite({ ...form, role: "MANAGER" }, owner)).toEqual({});
  });

  it("needs a branch unless all branches or an OWNER", () => {
    expect(validateInvite({ ...form, branchIds: [] }, owner).branchIds).toBeDefined();
    expect(validateInvite({ ...form, branchIds: [], allBranches: true }, owner)).toEqual({});
    expect(validateInvite({ ...form, branchIds: [], role: "OWNER" }, owner)).toEqual({});
  });

  it("refuses all branches from a manager without them", () => {
    expect(validateInvite({ ...form, allBranches: true }, managerA).branchIds).toBeDefined();
    expect(validateInvite({ ...form, allBranches: true }, managerAll)).toEqual({});
  });
});
