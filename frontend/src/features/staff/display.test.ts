import { describe, expect, it } from "vitest";

import { branchSummary, invitationChip, invitationDate, memberChip } from "./display";

describe("invitationChip (BR-036)", () => {
  it.each([
    ["PENDING", "Pending", "warning"],
    ["ACCEPTED", "Accepted", "success"],
    ["REVOKED", "Revoked", "error"],
    ["EXPIRED", "Expired", "neutral"],
  ] as const)("shows %s as %s", (status, label, tone) => {
    expect(invitationChip(status)).toEqual({ label, tone });
  });

  it("tags inactive members", () => {
    expect(memberChip("ACTIVE")).toEqual({ label: "Active", tone: "success" });
    expect(memberChip("INACTIVE")).toEqual({ label: "Inactive", tone: "neutral" });
  });
});

describe("branchSummary", () => {
  const names = new Map([
    ["a", "Colombo"],
    ["b", "Kandy"],
    ["c", "Galle"],
  ]);

  it("says all branches", () => {
    expect(branchSummary(true, [], names)).toBe("All branches");
  });

  it("lists up to two names, then a count", () => {
    expect(branchSummary(false, ["a"], names)).toBe("Colombo");
    expect(branchSummary(false, ["a", "b"], names)).toBe("Colombo, Kandy");
    expect(branchSummary(false, ["a", "b", "c"], names)).toBe("Colombo, Kandy +1");
  });

  it("counts branches it can't name", () => {
    expect(branchSummary(false, ["a", "x"], names)).toBe("Colombo +1");
    expect(branchSummary(false, ["x"], names)).toBe("1 branch");
    expect(branchSummary(false, ["x", "y"], names)).toBe("2 branches");
    expect(branchSummary(false, [], names)).toBe("No branches");
  });
});

describe("invitationDate", () => {
  const f = (iso: string) => iso.slice(0, 10);
  const base = { expiresAt: "2026-12-15T10:00:00Z", acceptedAt: null };

  it("shows the date that fits the status", () => {
    expect(invitationDate({ ...base, status: "PENDING" }, f)).toBe("Expires 2026-12-15");
    expect(invitationDate({ ...base, status: "EXPIRED" }, f)).toBe("Expired 2026-12-15");
    expect(invitationDate({ ...base, status: "ACCEPTED", acceptedAt: "2026-12-13T08:00:00Z" }, f)).toBe(
      "Accepted 2026-12-13",
    );
    expect(invitationDate({ ...base, status: "REVOKED" }, f)).toBe("—");
  });
});
