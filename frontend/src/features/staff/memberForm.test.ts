import { describe, expect, it } from "vitest";

import { memberPatch, memberToForm, validateMemberForm } from "./memberForm";
import type { Member } from "./types";

const active = new Set(["a", "b", "c"]);

const cashier: Member = {
  membershipId: "m1",
  userId: "u1",
  fullName: "Nimal Perera",
  email: "nimal@foodhub.lk",
  phone: null,
  role: "CASHIER",
  allBranches: false,
  branchIds: ["a", "b"],
  status: "ACTIVE",
  lastLoginAt: null,
};

describe("memberPatch (FR-016–FR-018, SRS 5.2)", () => {
  it("sends nothing when nothing changed", () => {
    expect(memberPatch(cashier, memberToForm(cashier), active)).toEqual({});
  });

  it("sends the role only", () => {
    expect(memberPatch(cashier, { ...memberToForm(cashier), role: "KITCHEN_STAFF" }, active)).toEqual({
      role: "KITCHEN_STAFF",
    });
  });

  it("sends the branches only, as a set", () => {
    expect(memberPatch(cashier, { ...memberToForm(cashier), branchIds: ["b", "a"] }, active)).toEqual({});
    expect(memberPatch(cashier, { ...memberToForm(cashier), branchIds: ["a", "c"] }, active)).toEqual({
      branchIds: ["a", "c"],
    });
  });

  it("sends the status only", () => {
    expect(memberPatch(cashier, { ...memberToForm(cashier), status: "INACTIVE" }, active)).toEqual({
      status: "INACTIVE",
    });
  });

  it("sends all branches without branch ids", () => {
    expect(memberPatch(cashier, { ...memberToForm(cashier), allBranches: true }, active)).toEqual({
      allBranches: true,
    });
  });

  it("sends the new branches when all branches is turned off", () => {
    const everywhere = { ...cashier, allBranches: true, branchIds: [] };
    expect(memberPatch(everywhere, { ...memberToForm(everywhere), allBranches: false, branchIds: ["c"] }, active)).toEqual({
      allBranches: false,
      branchIds: ["c"],
    });
  });

  it("gives a new OWNER all branches and no branch ids", () => {
    expect(memberPatch(cashier, { ...memberToForm(cashier), role: "OWNER" }, active)).toEqual({
      role: "OWNER",
      allBranches: true,
    });
  });

  it("sends a demoted OWNER's branches in the same request", () => {
    const owner = { ...cashier, role: "OWNER" as const, allBranches: true, branchIds: [] };
    expect(
      memberPatch(owner, { ...memberToForm(owner), role: "MANAGER", allBranches: false, branchIds: ["a"] }, active),
    ).toEqual({ role: "MANAGER", allBranches: false, branchIds: ["a"] });
  });

  it("leaves closed branches out of a changed set, but keeps them when the set is untouched", () => {
    const withClosed = { ...cashier, branchIds: ["a", "closed"] };
    expect(memberPatch(withClosed, memberToForm(withClosed), active)).toEqual({});
    expect(memberPatch(withClosed, { ...memberToForm(withClosed), branchIds: ["a", "closed", "b"] }, active)).toEqual({
      branchIds: ["a", "b"],
    });
  });
});

describe("validateMemberForm", () => {
  it("needs an active branch unless the member has all branches", () => {
    expect(validateMemberForm({ ...memberToForm(cashier), branchIds: [] }, active).branchIds).toBeDefined();
    expect(validateMemberForm({ ...memberToForm(cashier), branchIds: ["closed"] }, active).branchIds).toBeDefined();
    expect(validateMemberForm({ ...memberToForm(cashier), branchIds: ["a"] }, active)).toEqual({});
    expect(validateMemberForm({ ...memberToForm(cashier), allBranches: true, branchIds: [] }, active)).toEqual({});
    expect(validateMemberForm({ ...memberToForm(cashier), role: "OWNER", branchIds: [] }, active)).toEqual({});
  });
});
