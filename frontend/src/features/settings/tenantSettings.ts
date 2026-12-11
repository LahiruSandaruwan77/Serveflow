import { diffPatch } from "@/lib/patch";

import type { Tenant, UpdateTenantRequest } from "./api";

/* Business settings form (FR-072): what is sent, and the client checks. Pure, for tests. */

export type TenantForm = { name: string; timezone: string; currencyCode: string };
export type TenantErrors = Partial<Record<keyof TenantForm, string>>;

export const tenantToForm = (tenant: Tenant): TenantForm => ({
  name: tenant.name,
  timezone: tenant.timezone,
  currencyCode: tenant.currencyCode,
});

/**
 * Only the changed fields. A locked currency is never sent, even if the form somehow holds
 * another value, so the request can't fail with `CURRENCY_LOCKED` for it.
 */
export function tenantPatch(tenant: Tenant, form: TenantForm): UpdateTenantRequest {
  const next = { name: form.name.trim(), timezone: form.timezone, currencyCode: form.currencyCode.trim().toUpperCase() };
  const patch = diffPatch(tenantToForm(tenant), next);
  if (tenant.currencyLocked) delete patch.currencyCode;
  return patch;
}

export function validateTenantForm(form: TenantForm): TenantErrors {
  const errors: TenantErrors = {};
  const name = form.name.trim();
  if (!name) errors.name = "Enter your business name.";
  else if (name.length > 150) errors.name = "Use 150 characters or fewer.";
  if (!form.timezone) errors.timezone = "Choose a time zone.";
  if (!/^[A-Za-z]{3}$/.test(form.currencyCode.trim())) errors.currencyCode = "Choose a currency.";
  return errors;
}
