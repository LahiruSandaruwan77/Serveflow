"use client";

import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from "react";

import { toast } from "sonner";

import { Button } from "@/components/ui/Button";
import { SelectField, TextField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { PageHeader } from "@/components/ui/PageHeader";
import { StateCard } from "@/components/ui/StateCard";
import { useAuth } from "@/features/auth/AuthProvider";
import { useTenant } from "@/features/tenant/TenantContext";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors, messageForCode } from "@/lib/api/problem";
import { currencyOptions } from "@/lib/currency";
import { isEmptyPatch } from "@/lib/patch";
import { timeZoneOptions } from "@/lib/timezone";

import { getTenant, updateTenant, type Tenant } from "../api";
import { tenantPatch, tenantToForm, validateTenantForm, type TenantErrors, type TenantForm } from "../tenantSettings";
import { SettingsFormSkeleton } from "./SettingsFormSkeleton";

/*
 * `/t/{tenantId}/settings` (FR-010, FR-072, BR-017). OWNER only. New, follows design/demo-ui
 * `FormLibrary` fields in a white card like `CardLibrary`; "Tenant Settings" is a sidebar entry in
 * `DashboardSidebar` but has no drawn screen. Sends only the changed fields.
 */

type Load = { state: "loading" } | { state: "error"; message: string } | { state: "ready"; tenant: Tenant };

const fields = ["name", "timezone", "currencyCode"] as const;

export function BusinessSettingsPage() {
  const { tenantId, isOwner, reportTenantError } = useTenant();
  const [load, setLoad] = useState<Load>({ state: "loading" });

  const fetchTenant = useCallback(
    () =>
      getTenant(tenantId).then(
        (tenant) => setLoad({ state: "ready", tenant }),
        (error: unknown) => {
          if (!reportTenantError(error)) setLoad({ state: "error", message: errorMessage(error) });
        },
      ),
    [tenantId, reportTenantError],
  );

  useEffect(() => {
    if (isOwner) void fetchTenant();
  }, [fetchTenant, isOwner]);

  if (!isOwner) {
    return (
      <>
        <PageHeader title="Business settings" />
        <StateCard icon="lock" tone="warning" title="Only the owner can change business settings">
          Ask the restaurant owner if the business name, time zone or currency needs to change.
        </StateCard>
      </>
    );
  }

  if (load.state === "loading") return <SettingsFormSkeleton label="Loading business settings" />;

  if (load.state === "error") {
    return (
      <>
        <PageHeader title="Business settings" />
        <StateCard
          icon="alert"
          tone="error"
          title="Business settings could not be loaded"
          actions={
            <Button
              variant="outline"
              icon="refresh"
              onClick={() => {
                setLoad({ state: "loading" });
                void fetchTenant();
              }}
            >
              Try again
            </Button>
          }
        >
          {load.message} Your data has not been changed.
        </StateCard>
      </>
    );
  }

  return (
    <SettingsForm
      tenant={load.tenant}
      onTenant={(tenant) => setLoad({ state: "ready", tenant })}
      onReload={fetchTenant}
    />
  );
}

function SettingsForm({
  tenant,
  onTenant,
  onReload,
}: {
  tenant: Tenant;
  onTenant: (tenant: Tenant) => void;
  /** Loads the tenant again, e.g. after `CURRENCY_LOCKED`. */
  onReload: () => Promise<void>;
}) {
  const { tenantId, reportTenantError } = useTenant();
  const { reloadMe } = useAuth();
  const [form, setForm] = useState<TenantForm>(() => tenantToForm(tenant));
  const [errors, setErrors] = useState<TenantErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const formRef = useRef<HTMLFormElement>(null);

  const patch = tenantPatch(tenant, form);
  const dirty = !isEmptyPatch(patch);

  const timeZones = useMemo(() => {
    const options = timeZoneOptions();
    return options.some((o) => o.value === tenant.timezone)
      ? options
      : [{ value: tenant.timezone, label: tenant.timezone.replaceAll("_", " ") }, ...options];
  }, [tenant.timezone]);
  const currencies = useMemo(() => currencyOptions(tenant.currencyCode), [tenant.currencyCode]);

  const set = (field: keyof TenantForm) => (event: { target: { value: string } }) => {
    setForm((f) => ({ ...f, [field]: event.target.value }));
    if (errors[field]) setErrors((e) => ({ ...e, [field]: undefined }));
  };

  const focusFirst = (found: TenantErrors) => {
    const first = fields.find((f) => found[f]);
    if (first) formRef.current?.querySelector<HTMLElement>(`[name="${first}"]`)?.focus();
  };

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (pending || !dirty) return;
    setFormError(null);
    const found = validateTenantForm(form);
    setErrors(found);
    if (Object.keys(found).length) return focusFirst(found);

    setPending(true);
    try {
      const next = await updateTenant(tenantId, patch);
      setPending(false);
      onTenant(next);
      setForm(tenantToForm(next));
      toast.success("Business settings saved");
      // The business name shows in the workspace switcher and the breadcrumb, which read /me.
      if (patch.name !== undefined) void reloadMe().catch(() => undefined);
    } catch (error) {
      setPending(false);
      if (reportTenantError(error)) return;
      const code = error instanceof ApiError ? error.code : undefined;
      if (code === "CURRENCY_LOCKED") {
        // Orders arrived since the page loaded: show the lock and the saved currency.
        setForm((f) => ({ ...f, currencyCode: tenant.currencyCode }));
        setErrors({ currencyCode: errorMessage(error) });
        void onReload();
        return;
      }
      const server: TenantErrors = fieldErrors(error, (path) =>
        (fields as readonly string[]).includes(path) ? path : undefined,
      );
      setErrors(server);
      if (fields.some((f) => server[f])) focusFirst(server);
      else setFormError(errorMessage(error));
    }
  }

  return (
    <>
      <PageHeader title="Business settings" />
      <form ref={formRef} onSubmit={submit} noValidate className="flex max-w-3xl flex-col gap-5 pb-8">
        <FormAlert tone="error">{formError}</FormAlert>

        <section className="rounded-2xl border border-line bg-white p-5 shadow-card sm:p-6">
          <h2 className="mb-4 text-base font-bold tracking-[-0.01em] text-ink">Business</h2>
          <div className="grid grid-cols-1 gap-x-4 gap-y-5 sm:grid-cols-2">
            <TextField
              label="Business name"
              name="name"
              autoComplete="organization"
              maxLength={150}
              required
              value={form.name}
              onChange={set("name")}
              error={errors.name}
            />
            <TextField
              label="Short name"
              name="slug"
              value={tenant.slug}
              readOnly
              disabled
              spellCheck={false}
              helper="Set at registration. It can't change."
            />
          </div>
        </section>

        <section className="rounded-2xl border border-line bg-white p-5 shadow-card sm:p-6">
          <h2 className="mb-4 text-base font-bold tracking-[-0.01em] text-ink">Region</h2>
          <div className="grid grid-cols-1 gap-x-4 gap-y-5 sm:grid-cols-2">
            <SelectField
              label="Default time zone"
              name="timezone"
              searchPlaceholder="Search time zones"
              options={timeZones}
              value={form.timezone}
              onChange={set("timezone")}
              error={errors.timezone}
              helper="Used for new branches. Existing branches keep their own time zone."
            />
            <SelectField
              label="Currency"
              name="currencyCode"
              searchPlaceholder="Search currencies"
              options={currencies}
              value={form.currencyCode}
              onChange={set("currencyCode")}
              error={errors.currencyCode}
              disabled={tenant.currencyLocked}
              helper={tenant.currencyLocked ? messageForCode("CURRENCY_LOCKED") : undefined}
            />
          </div>
        </section>

        <div className="flex justify-end">
          <Button type="submit" pending={pending} pendingLabel="Saving…" disabled={!dirty} className="w-full sm:w-auto">
            Save changes
          </Button>
        </div>
      </form>
    </>
  );
}
