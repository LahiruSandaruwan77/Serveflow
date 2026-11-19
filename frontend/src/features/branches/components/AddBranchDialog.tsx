"use client";

import { useMemo, useRef, useState, type FormEvent } from "react";

import { Button } from "@/components/ui/Button";
import { Dialog } from "@/components/ui/Dialog";
import { SelectField, TextField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors } from "@/lib/api/problem";
import { percentToRate, validatePercent } from "@/lib/rates";

import { createBranch, type Branch, type Restaurant } from "../api";

/*
 * "Add branch" form (FR-012, FR-013), OWNER only. New, follows the design/demo-ui form modal
 * (`DialogLibrary` → "Add menu item") and the AUTH-04 branch fields.
 */

const fields = ["restaurantId", "name", "code", "address", "phone", "timezone", "serviceChargeRate", "taxRate"] as const;
type Field = (typeof fields)[number];
type Values = Record<Field, string>;
type Errors = Partial<Record<Field, string>>;

const BRANCH_CODE = /^[A-Z0-9-]{2,20}$/;

function validate(v: Values): Errors {
  const e: Errors = {};
  if (!v.restaurantId) e.restaurantId = "Choose a restaurant.";
  if (!v.name.trim()) e.name = "Enter a branch name.";
  else if (v.name.trim().length > 150) e.name = "Use 150 characters or fewer.";
  if (!v.code.trim()) e.code = "Enter a branch code.";
  else if (!BRANCH_CODE.test(v.code.trim())) e.code = "Use 2–20 letters, numbers or hyphens, e.g. KDY-01.";
  if (v.address.trim().length > 300) e.address = "Use 300 characters or fewer.";
  if (v.phone.trim().length > 30) e.phone = "Use 30 characters or fewer.";
  const sc = validatePercent(v.serviceChargeRate);
  if (sc) e.serviceChargeRate = sc;
  const tax = validatePercent(v.taxRate);
  if (tax) e.taxRate = tax;
  return e;
}

const blankToNull = (s: string) => (s.trim() ? s.trim() : null);

export function AddBranchDialog({
  open,
  onClose,
  onCreated,
  onTenantError,
  onRestaurantsStale,
  tenantId,
  restaurants,
}: {
  open: boolean;
  onClose: () => void;
  onCreated: (branch: Branch) => void;
  onTenantError: (error: unknown) => boolean;
  onRestaurantsStale: () => void;
  tenantId: string;
  restaurants: Restaurant[];
}) {
  const active = useMemo(() => restaurants.filter((r) => r.status === "ACTIVE"), [restaurants]);
  const empty = useMemo<Values>(
    () => ({
      restaurantId: active.length === 1 ? active[0].id : "",
      name: "",
      code: "",
      address: "",
      phone: "",
      timezone: "",
      serviceChargeRate: "",
      taxRate: "",
    }),
    [active],
  );
  const [values, setValues] = useState<Values>(empty);
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const formRef = useRef<HTMLFormElement>(null);

  const timeZones = useMemo(() => {
    try {
      return Intl.supportedValuesOf("timeZone");
    } catch {
      return [] as string[];
    }
  }, []);

  // The parent remounts this dialog (new `key`) each time it opens, so state starts fresh and the
  // form keeps its content while the close animation plays.
  const close = () => {
    if (!pending) onClose();
  };

  const set = (field: Field) => (event: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => {
    const value = field === "code" ? event.target.value.toUpperCase() : event.target.value;
    setValues((v) => ({ ...v, [field]: value }));
    if (errors[field]) setErrors((e) => ({ ...e, [field]: undefined }));
  };
  const prop = (field: Field) => ({ name: field, value: values[field], onChange: set(field), error: errors[field] });

  const focusFirst = (found: Errors) => {
    const first = fields.find((f) => found[f]);
    if (first) requestAnimationFrame(() => formRef.current?.querySelector<HTMLElement>(`[name="${first}"]`)?.focus());
  };

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (pending) return;
    setFormError(null);
    const found = validate(values);
    setErrors(found);
    if (Object.keys(found).length) return focusFirst(found);

    setPending(true);
    try {
      const branch = await createBranch(tenantId, {
        restaurantId: values.restaurantId,
        name: values.name.trim(),
        code: values.code.trim().toUpperCase(),
        address: blankToNull(values.address),
        phone: blankToNull(values.phone),
        timezone: values.timezone || null,
        serviceChargeRate: percentToRate(values.serviceChargeRate),
        taxRate: percentToRate(values.taxRate),
      });
      setPending(false);
      onCreated(branch);
    } catch (error) {
      setPending(false);
      if (onTenantError(error)) return;
      const code = error instanceof ApiError ? error.code : undefined;
      let server = fieldErrors(error) as Errors;
      if (code === "BRANCH_CODE_TAKEN") {
        server = { code: `${values.code.trim().toUpperCase()} is already used by another branch. Choose a different code.` };
      } else if (code === "RESTAURANT_NOT_FOUND") {
        server = { restaurantId: errorMessage(error) };
        onRestaurantsStale();
      }
      setErrors(server);
      if (Object.keys(server).length) focusFirst(server);
      else setFormError(errorMessage(error));
    }
  }

  return (
    <Dialog
      open={open}
      onClose={close}
      busy={pending}
      eyebrow="New branch"
      title="Add a branch"
      footer={
        <>
          <Button variant="ghost" onClick={close} disabled={pending}>
            Cancel
          </Button>
          <Button type="submit" form="add-branch-form" icon="plus" pending={pending} pendingLabel="Adding branch…">
            Add branch
          </Button>
        </>
      }
    >
      <form id="add-branch-form" ref={formRef} onSubmit={submit} noValidate className="flex flex-col gap-5">
        <FormAlert tone="error">{formError}</FormAlert>

        {active.length === 1 ? (
          <div className="rounded-control border border-dashed border-line bg-surface-2 px-3 py-2.5 text-sm">
            <span className="text-muted">Restaurant</span>{" "}
            <b className="font-semibold text-ink">{active[0].name}</b>
            {errors.restaurantId && <p className="mt-1 text-[13px] text-error">{errors.restaurantId}</p>}
          </div>
        ) : (
          <SelectField label="Restaurant" required {...prop("restaurantId")}>
            <option value="" disabled>
              Choose a restaurant
            </option>
            {active.map((r) => (
              <option key={r.id} value={r.id}>
                {r.name}
              </option>
            ))}
          </SelectField>
        )}

        <div className="grid grid-cols-1 gap-x-4 gap-y-5 sm:grid-cols-2">
          <TextField label="Branch name" placeholder="Kandy" required {...prop("name")} />
          <TextField
            label="Branch code"
            placeholder="KDY-01"
            helper="Unique in your business. 2–20 letters, numbers or hyphens."
            autoCapitalize="characters"
            spellCheck={false}
            maxLength={20}
            required
            {...prop("code")}
          />
          <TextField label="Address" autoComplete="street-address" helper="Optional" containerClassName="sm:col-span-2" {...prop("address")} />
          <TextField label="Phone" type="tel" inputMode="tel" helper="Optional" {...prop("phone")} />
          <SelectField label="Time zone" helper="Used for this branch's business day." {...prop("timezone")}>
            <option value="">Same as business</option>
            {timeZones.map((zone) => (
              <option key={zone} value={zone}>
                {zone.replaceAll("_", " ")}
              </option>
            ))}
          </SelectField>
          <TextField label="Service charge" inputMode="decimal" placeholder="10" suffix="%" helper="Leave blank for 0%." {...prop("serviceChargeRate")} />
          <TextField label="Tax rate" inputMode="decimal" placeholder="18" suffix="%" helper="Leave blank for 0%." {...prop("taxRate")} />
        </div>
      </form>
    </Dialog>
  );
}
