import { describe, expect, it } from "vitest";

import type { Tenant } from "./api";
import { tenantPatch, tenantToForm, validateTenantForm } from "./tenantSettings";

const tenant: Tenant = {
  id: "t1",
  name: "FoodHub Group",
  slug: "foodhub-group",
  status: "ACTIVE",
  currencyCode: "LKR",
  timezone: "Asia/Colombo",
  currencyLocked: false,
};

describe("tenantPatch (FR-072)", () => {
  it("sends nothing for an unchanged form", () => {
    expect(tenantPatch(tenant, tenantToForm(tenant))).toEqual({});
    expect(tenantPatch(tenant, { ...tenantToForm(tenant), name: "  FoodHub Group " })).toEqual({});
  });

  it("sends only the changed fields", () => {
    expect(tenantPatch(tenant, { ...tenantToForm(tenant), timezone: "Asia/Kolkata" })).toEqual({ timezone: "Asia/Kolkata" });
    expect(tenantPatch(tenant, { ...tenantToForm(tenant), name: "FoodHub", currencyCode: "usd" })).toEqual({
      name: "FoodHub",
      currencyCode: "USD",
    });
  });

  it("never sends a locked currency", () => {
    const locked = { ...tenant, currencyLocked: true };
    expect(tenantPatch(locked, { ...tenantToForm(locked), currencyCode: "USD" })).toEqual({});
    expect(tenantPatch(locked, { ...tenantToForm(locked), currencyCode: "USD", name: "New" })).toEqual({ name: "New" });
  });
});

describe("validateTenantForm", () => {
  it("accepts the loaded tenant", () => {
    expect(validateTenantForm(tenantToForm(tenant))).toEqual({});
  });

  it("needs a name of at most 150 characters", () => {
    expect(validateTenantForm({ ...tenantToForm(tenant), name: " " }).name).toBeDefined();
    expect(validateTenantForm({ ...tenantToForm(tenant), name: "x".repeat(151) }).name).toBeDefined();
    expect(validateTenantForm({ ...tenantToForm(tenant), name: "x".repeat(150) })).toEqual({});
  });
});
