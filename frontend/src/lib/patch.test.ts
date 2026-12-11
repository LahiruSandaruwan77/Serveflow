import { describe, expect, it } from "vitest";

import { blankToNull, diffPatch, isEmptyPatch, pick } from "./patch";

describe("diffPatch (SRS 5.2 PATCH semantics)", () => {
  const loaded = { name: "Colombo", address: "42 Galle Road" as string | null, taxRate: 0.18, qr: true };

  it("sends nothing for an unchanged form", () => {
    const patch = diffPatch(loaded, { ...loaded });
    expect(patch).toEqual({});
    expect(isEmptyPatch(patch)).toBe(true);
  });

  it("sends only the changed fields", () => {
    expect(diffPatch(loaded, { ...loaded, name: "Colombo 03", qr: false })).toEqual({ name: "Colombo 03", qr: false });
  });

  it("keeps an explicit null, which clears the field", () => {
    const patch = diffPatch(loaded, { ...loaded, address: null });
    expect(patch).toEqual({ address: null });
    expect("address" in patch).toBe(true);
  });

  it("sends a value that replaces a null", () => {
    expect(diffPatch({ ...loaded, address: null }, loaded)).toEqual({ address: "42 Galle Road" });
  });

  it("compares numbers by value, so a round trip through a percentage is no change", () => {
    expect(diffPatch(loaded, { ...loaded, taxRate: 0.18 })).toEqual({});
    expect(diffPatch(loaded, { ...loaded, taxRate: 0.1825 })).toEqual({ taxRate: 0.1825 });
  });

  it("treats id lists as sets", () => {
    const ids = { branchIds: ["b", "a"] as readonly string[] };
    expect(diffPatch(ids, { branchIds: ["a", "b"] })).toEqual({});
    expect(diffPatch(ids, { branchIds: ["a"] })).toEqual({ branchIds: ["a"] });
    expect(diffPatch(ids, { branchIds: ["a", "c"] })).toEqual({ branchIds: ["a", "c"] });
  });
});

describe("pick and blankToNull", () => {
  it("picks the listed keys only", () => {
    expect(pick({ a: 1, b: 2, c: 3 }, ["a", "c"])).toEqual({ a: 1, c: 3 });
  });

  it("turns blank text into null and trims the rest", () => {
    expect(blankToNull("   ")).toBeNull();
    expect(blankToNull(" 077 123 4567 ")).toBe("077 123 4567");
  });
});
