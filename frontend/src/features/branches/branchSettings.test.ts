import { describe, expect, it } from "vitest";

import type { Branch } from "./api";
import {
  ALL_FIELDS,
  DETAIL_FIELDS,
  OPERATIONAL_FIELDS,
  branchPatch,
  branchToForm,
  editableFields,
  validateBranchForm,
} from "./branchSettings";

const branch: Branch = {
  id: "b1",
  restaurantId: "r1",
  name: "Colombo",
  code: "BHC-CMB",
  address: "42 Galle Road, Colombo 03",
  phone: null,
  email: "colombo@foodhub.lk",
  timezone: "Asia/Colombo",
  serviceChargeRate: 0.1,
  taxRate: 0.18,
  qrOrderingEnabled: true,
  qrAutoAccept: false,
  status: "ACTIVE",
};

describe("branchToForm", () => {
  it("shows rates as percentages and empty optional fields as blank", () => {
    expect(branchToForm({ ...branch, serviceChargeRate: 0.075, taxRate: 0.1825 })).toMatchObject({
      serviceChargeRate: "7.5",
      taxRate: "18.25",
      phone: "",
    });
  });
});

describe("branchPatch (FR-073, SRS 2.5)", () => {
  it("sends nothing when nothing changed", () => {
    for (const role of ["OWNER", "MANAGER"] as const) {
      expect(branchPatch(role, branch, branchToForm(branch))).toEqual({});
    }
  });

  it("sends only the changed fields, with rates as fractions", () => {
    const form = { ...branchToForm(branch), taxRate: "18.25", serviceChargeRate: "7.5", name: " Colombo 03 " };
    expect(branchPatch("OWNER", branch, form)).toEqual({ name: "Colombo 03", serviceChargeRate: 0.075, taxRate: 0.1825 });
  });

  it("clears a nullable field with null", () => {
    const form = { ...branchToForm(branch), address: "  ", email: "" };
    expect(branchPatch("OWNER", branch, form)).toEqual({ address: null, email: null });
  });

  it("upper-cases and trims the code before comparing", () => {
    expect(branchPatch("OWNER", branch, { ...branchToForm(branch), code: " bhc-cmb " })).toEqual({});
    expect(branchPatch("OWNER", branch, { ...branchToForm(branch), code: "bhc-02" })).toEqual({ code: "BHC-02" });
  });

  it("treats a blank rate as 0%", () => {
    expect(branchPatch("OWNER", branch, { ...branchToForm(branch), serviceChargeRate: "" })).toEqual({
      serviceChargeRate: 0,
    });
  });

  it("never lets a MANAGER send an owner-only field, even a changed one", () => {
    const form = {
      ...branchToForm(branch),
      name: "Renamed",
      code: "NEW-01",
      address: "",
      phone: "011 234 5678",
      email: "x@y.lk",
      timezone: "Asia/Kolkata",
      status: "INACTIVE" as const,
      taxRate: "15",
      qrAutoAccept: true,
    };
    const patch = branchPatch("MANAGER", branch, form);
    expect(patch).toEqual({ taxRate: 0.15, qrAutoAccept: true });
    for (const field of [...DETAIL_FIELDS, "status"]) expect(patch).not.toHaveProperty(field);
  });

  it("limits the body to the section being saved", () => {
    const form = { ...branchToForm(branch), name: "Renamed", taxRate: "15" };
    expect(branchPatch("OWNER", branch, form, OPERATIONAL_FIELDS)).toEqual({ taxRate: 0.15 });
    expect(branchPatch("OWNER", branch, form, DETAIL_FIELDS)).toEqual({ name: "Renamed" });
    expect(branchPatch("OWNER", branch, { ...form, status: "INACTIVE" }, ["status"])).toEqual({ status: "INACTIVE" });
  });

  it.each(["CASHIER", "KITCHEN_STAFF"] as const)("lets %s send nothing", (role) => {
    expect(editableFields(role)).toEqual([]);
    expect(branchPatch(role, branch, { ...branchToForm(branch), taxRate: "15" })).toEqual({});
  });

  it("lists the four operational fields for a MANAGER and every field for an OWNER", () => {
    expect(editableFields("MANAGER")).toEqual(["serviceChargeRate", "taxRate", "qrOrderingEnabled", "qrAutoAccept"]);
    expect(editableFields("OWNER")).toEqual(ALL_FIELDS);
  });
});

describe("validateBranchForm", () => {
  const ok = branchToForm(branch);

  it("accepts the loaded branch", () => {
    expect(validateBranchForm(ok, ALL_FIELDS)).toEqual({});
  });

  it.each(["KDY-01", "AB", "a1-b2", "ABCDEFGHIJ0123456789"])("accepts the code %s", (code) => {
    expect(validateBranchForm({ ...ok, code }, ["code"])).toEqual({});
  });

  it.each(["A", "", "KDY 01", "KDY_01", "ABCDEFGHIJ01234567890", "කැන්ඩි"])("rejects the code %s", (code) => {
    expect(validateBranchForm({ ...ok, code }, ["code"]).code).toBeDefined();
  });

  it("checks lengths, email and rates", () => {
    const errors = validateBranchForm(
      { ...ok, name: "x".repeat(151), address: "x".repeat(301), phone: "1".repeat(31), email: "nope", taxRate: "101" },
      ALL_FIELDS,
    );
    expect(Object.keys(errors).sort()).toEqual(["address", "email", "name", "phone", "taxRate"]);
  });

  it("checks only the fields being saved", () => {
    expect(validateBranchForm({ ...ok, name: "", taxRate: "abc" }, OPERATIONAL_FIELDS)).toEqual({
      taxRate: expect.any(String),
    });
  });
});
