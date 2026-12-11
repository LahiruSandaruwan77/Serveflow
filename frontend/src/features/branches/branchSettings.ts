import type { TenantRole } from "@/features/auth/types";
import { blankToNull, diffPatch, pick } from "@/lib/patch";
import { percentToRate, rateToPercent, validatePercent } from "@/lib/rates";

import type { Branch, UpdateBranchRequest } from "./api";

/*
 * Branch settings form (FR-012, FR-013, FR-073) and the rule for what each role may send (SRS
 * 2.5). Pure, so the role-to-payload rule is tested without rendering.
 */

/** Operational settings: OWNER, and MANAGER of the branch. */
export const OPERATIONAL_FIELDS = ["serviceChargeRate", "taxRate", "qrOrderingEnabled", "qrAutoAccept"] as const;
/** Branch details: OWNER only. Status is changed on its own, after a confirmation. */
export const DETAIL_FIELDS = ["name", "code", "address", "phone", "email", "timezone"] as const;
export const ALL_FIELDS = [...DETAIL_FIELDS, "status", ...OPERATIONAL_FIELDS] as const;

export type BranchField = (typeof ALL_FIELDS)[number];
type TextField = (typeof DETAIL_FIELDS)[number] | "serviceChargeRate" | "taxRate";

/** What the form holds: text as typed, rates as percentages. */
export type BranchForm = Record<TextField, string> & {
  status: Branch["status"];
  qrOrderingEnabled: boolean;
  qrAutoAccept: boolean;
};

/** Every field in API form, so it can be compared with the loaded branch. */
type BranchValues = Required<UpdateBranchRequest>;

export const canEditDetails = (role: TenantRole) => role === "OWNER";
export const canEditOperations = (role: TenantRole) => role === "OWNER" || role === "MANAGER";

/** The fields a role may send in `PATCH /branches/{id}`. */
export function editableFields(role: TenantRole): readonly BranchField[] {
  if (canEditDetails(role)) return ALL_FIELDS;
  if (canEditOperations(role)) return OPERATIONAL_FIELDS;
  return [];
}

export function branchToForm(branch: Branch): BranchForm {
  return {
    name: branch.name,
    code: branch.code,
    address: branch.address ?? "",
    phone: branch.phone ?? "",
    email: branch.email ?? "",
    timezone: branch.timezone,
    status: branch.status,
    serviceChargeRate: rateToPercent(branch.serviceChargeRate),
    taxRate: rateToPercent(branch.taxRate),
    qrOrderingEnabled: branch.qrOrderingEnabled,
    qrAutoAccept: branch.qrAutoAccept,
  };
}

const loadedValues = (branch: Branch): BranchValues => ({
  name: branch.name,
  code: branch.code,
  address: branch.address,
  phone: branch.phone,
  email: branch.email,
  timezone: branch.timezone,
  status: branch.status,
  serviceChargeRate: Number(branch.serviceChargeRate),
  taxRate: Number(branch.taxRate),
  qrOrderingEnabled: branch.qrOrderingEnabled,
  qrAutoAccept: branch.qrAutoAccept,
});

const formValues = (form: BranchForm): BranchValues => ({
  name: form.name.trim(),
  code: form.code.trim().toUpperCase(),
  address: blankToNull(form.address),
  phone: blankToNull(form.phone),
  email: blankToNull(form.email),
  timezone: form.timezone,
  status: form.status,
  // A blank rate field means 0%, as when the branch was created.
  serviceChargeRate: percentToRate(form.serviceChargeRate) ?? 0,
  taxRate: percentToRate(form.taxRate) ?? 0,
  qrOrderingEnabled: form.qrOrderingEnabled,
  qrAutoAccept: form.qrAutoAccept,
});

/**
 * The PATCH body for saving `fields` of the form: only the fields that changed, and only those
 * the role may send. A MANAGER never sends an OWNER-only field, even unchanged, because the
 * server would refuse the whole request with `BRANCH_FIELD_FORBIDDEN`.
 */
export function branchPatch(
  role: TenantRole,
  loaded: Branch,
  form: BranchForm,
  fields: readonly BranchField[] = ALL_FIELDS,
): UpdateBranchRequest {
  const allowed = editableFields(role).filter((f) => fields.includes(f));
  return diffPatch(pick(loadedValues(loaded), allowed), pick(formValues(form), allowed)) as UpdateBranchRequest;
}

export const BRANCH_CODE = /^[A-Z0-9-]{2,20}$/;
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export type BranchErrors = Partial<Record<BranchField, string>>;

/** Client checks for the fields being saved; the server checks them all again. */
export function validateBranchForm(form: BranchForm, fields: readonly BranchField[]): BranchErrors {
  const errors: BranchErrors = {};
  const has = (f: BranchField) => fields.includes(f);
  if (has("name")) {
    const name = form.name.trim();
    if (!name) errors.name = "Enter a branch name.";
    else if (name.length > 150) errors.name = "Use 150 characters or fewer.";
  }
  if (has("code")) {
    const code = form.code.trim().toUpperCase();
    if (!code) errors.code = "Enter a branch code.";
    else if (!BRANCH_CODE.test(code)) errors.code = "Use 2–20 letters, numbers or hyphens, e.g. KDY-01.";
  }
  if (has("address") && form.address.trim().length > 300) errors.address = "Use 300 characters or fewer.";
  if (has("phone") && form.phone.trim().length > 30) errors.phone = "Use 30 characters or fewer.";
  if (has("email")) {
    const email = form.email.trim();
    if (email && (!EMAIL.test(email) || email.length > 254)) errors.email = "Enter an email like branch@restaurant.lk.";
  }
  if (has("timezone") && !form.timezone) errors.timezone = "Choose a time zone.";
  for (const f of ["serviceChargeRate", "taxRate"] as const) {
    if (has(f)) {
      const message = validatePercent(form[f]);
      if (message) errors[f] = message;
    }
  }
  return errors;
}
