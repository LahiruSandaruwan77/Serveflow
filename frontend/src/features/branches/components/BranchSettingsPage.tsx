"use client";

import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type FormEvent,
  type ReactNode,
  type RefObject,
} from "react";

import { toast } from "sonner";

import { Button, ButtonLink } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { SelectField, TextField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { PageHeader } from "@/components/ui/PageHeader";
import { StateCard } from "@/components/ui/StateCard";
import { StatusPill } from "@/components/ui/StatusPill";
import { Switch } from "@/components/ui/Switch";
import { useTenant } from "@/features/tenant/TenantContext";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors } from "@/lib/api/problem";
import { cn } from "@/lib/cn";
import { isEmptyPatch, pick } from "@/lib/patch";
import { formatRate } from "@/lib/rates";
import { timeZoneOptions } from "@/lib/timezone";

import { getBranch, updateBranch, type Branch } from "../api";
import {
  DETAIL_FIELDS,
  OPERATIONAL_FIELDS,
  branchPatch,
  branchToForm,
  canEditDetails,
  canEditOperations,
  validateBranchForm,
  type BranchErrors,
  type BranchField,
  type BranchForm,
} from "../branchSettings";
import { BranchSettingsSkeleton } from "./BranchSettingsSkeleton";

/*
 * `/t/{tenantId}/branches/{branchId}` (FR-012, FR-013, FR-073, SRS 2.5). New, follows design/demo-ui
 * `FormLibrary` (fields, `.ds-switch`) in white cards like `CardLibrary`, and the
 * `DialogLibrary` destructive confirmation for deactivating. Operational settings for OWNER and
 * the branch's MANAGER; details and status for OWNER only (a MANAGER sees them read-only). Each
 * card saves on its own and sends only its changed fields (`branchPatch`).
 */

type Load =
  | { state: "loading" }
  | { state: "error"; message: string; code?: string }
  | { state: "ready"; branch: Branch };

export function BranchSettingsPage({ branchId }: { branchId: string }) {
  const { tenantId, membership, reportTenantError } = useTenant();
  const role = membership.role;
  const [load, setLoad] = useState<Load>({ state: "loading" });

  const fetchBranch = useCallback(
    () =>
      getBranch(tenantId, branchId).then(
        (branch) => setLoad({ state: "ready", branch }),
        (error: unknown) => {
          if (reportTenantError(error)) return;
          setLoad({
            state: "error",
            message: errorMessage(error),
            code: error instanceof ApiError ? error.code : undefined,
          });
        },
      ),
    [tenantId, branchId, reportTenantError],
  );

  useEffect(() => {
    if (canEditOperations(role)) void fetchBranch();
  }, [fetchBranch, role]);

  const backLink = (
    <ButtonLink href={`/t/${tenantId}/branches`} variant="ghost" size="sm" icon="arrowLeft" className="-ml-3 mb-3">
      All branches
    </ButtonLink>
  );

  if (!canEditOperations(role)) {
    return (
      <>
        <PageHeader title="Branch settings" />
        <StateCard icon="lock" tone="warning" title="Only owners and managers can change branch settings">
          Ask the restaurant owner if a setting at your branch needs to change.
        </StateCard>
      </>
    );
  }

  if (load.state === "loading") return <BranchSettingsSkeleton />;

  if (load.state === "error") {
    const gone = load.code === "BRANCH_NOT_FOUND" || load.code === "BRANCH_FORBIDDEN";
    return (
      <>
        <PageHeader title="Branch settings" />
        {backLink}
        <StateCard
          icon={gone ? "store" : "alert"}
          tone={gone ? "warning" : "error"}
          title={gone ? "This branch can't be opened" : "The branch could not be loaded"}
          actions={
            !gone && (
              <Button
                variant="outline"
                icon="refresh"
                onClick={() => {
                  setLoad({ state: "loading" });
                  void fetchBranch();
                }}
              >
                Try again
              </Button>
            )
          }
        >
          {load.message}
          {!gone && " Your data has not been changed."}
        </StateCard>
      </>
    );
  }

  return (
    <BranchSettings
      key={load.branch.id}
      branch={load.branch}
      backLink={backLink}
      onSaved={(branch) => setLoad({ state: "ready", branch })}
    />
  );
}

function BranchSettings({
  branch,
  backLink,
  onSaved,
}: {
  branch: Branch;
  backLink: ReactNode;
  onSaved: (branch: Branch) => void;
}) {
  const { tenantId, membership, reportTenantError } = useTenant();
  const role = membership.role;
  const owner = canEditDetails(role);
  const [form, setForm] = useState<BranchForm>(() => branchToForm(branch));
  const [confirmOpen, setConfirmOpen] = useState(false);
  // A new key each time it opens, so it starts fresh and keeps its content while it closes.
  const [confirmKey, setConfirmKey] = useState(0);

  const set = <K extends keyof BranchForm>(field: K, value: BranchForm[K]) =>
    setForm((f) => ({ ...f, [field]: value }));

  // After a save, the saved section takes the server's values; unsaved edits elsewhere stay.
  const saved = (next: Branch, fields: readonly BranchField[]) => {
    setForm((f) => ({ ...f, ...pick(branchToForm(next), fields) }));
    onSaved(next);
  };

  return (
    <>
      {backLink}
      <PageHeader
        title={branch.name}
        showTitle
        actions={
          <StatusPill tone={branch.status === "ACTIVE" ? "success" : "neutral"} dot>
            {branch.status === "ACTIVE" ? "Active" : "Inactive"}
          </StatusPill>
        }
      />
      <p className="-mt-3 mb-5 font-mono text-[13px] text-muted">{branch.code}</p>

      <div className="flex max-w-3xl flex-col gap-5 pb-8">
        <OperationalCard
          branch={branch}
          form={form}
          set={set}
          onSaved={(next) => saved(next, OPERATIONAL_FIELDS)}
          onTenantError={reportTenantError}
          tenantId={tenantId}
        />
        {owner ? (
          <DetailsCard
            branch={branch}
            form={form}
            set={set}
            onSaved={(next) => saved(next, DETAIL_FIELDS)}
            onTenantError={reportTenantError}
            tenantId={tenantId}
          />
        ) : (
          <ReadOnlyDetails branch={branch} />
        )}
        {owner && (
          <Card title="Status">
            <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
              <p className="text-sm text-muted">
                {branch.status === "ACTIVE"
                  ? "This branch is open for business."
                  : "This branch is inactive. Its settings and history are kept."}
              </p>
              <Button
                variant={branch.status === "ACTIVE" ? "outline" : "primary"}
                className={cn("shrink-0", branch.status === "ACTIVE" && "border-[#fecaca] text-error hover:bg-[#fef2f2]")}
                onClick={() => {
                  setConfirmKey((k) => k + 1);
                  setConfirmOpen(true);
                }}
              >
                {branch.status === "ACTIVE" ? "Deactivate branch" : "Reactivate branch"}
              </Button>
            </div>
          </Card>
        )}
      </div>

      {owner && (
        <StatusConfirm
          key={confirmKey}
          open={confirmOpen}
          branch={branch}
          tenantId={tenantId}
          onClose={() => setConfirmOpen(false)}
          onTenantError={reportTenantError}
          onSaved={(next) => {
            setConfirmOpen(false);
            saved(next, ["status"]);
            toast.success(next.status === "ACTIVE" ? "Branch reactivated" : "Branch deactivated", {
              description: next.name,
            });
          }}
        />
      )}
    </>
  );
}

function Card({ title, children, className }: { title: string; children: ReactNode; className?: string }) {
  return (
    <section className={cn("rounded-2xl border border-line bg-white p-5 shadow-card sm:p-6", className)}>
      <h2 className="mb-4 text-base font-bold tracking-[-0.01em] text-ink">{title}</h2>
      {children}
    </section>
  );
}

/** Saving one card: validate its fields, send its changed fields, map the errors. */
function useSectionSave({
  branch,
  form,
  fields,
  tenantId,
  onSaved,
  onTenantError,
  successTitle,
  formRef,
}: {
  formRef: RefObject<HTMLFormElement | null>;
  branch: Branch;
  form: BranchForm;
  fields: readonly BranchField[];
  tenantId: string;
  onSaved: (branch: Branch) => void;
  onTenantError: (error: unknown) => boolean;
  successTitle: string;
}) {
  const { membership } = useTenant();
  const [errors, setErrors] = useState<BranchErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const patch = useMemo(() => branchPatch(membership.role, branch, form, fields), [membership.role, branch, form, fields]);
  const dirty = !isEmptyPatch(patch);

  const focusFirst = (found: BranchErrors) => {
    const first = fields.find((f) => found[f]);
    if (first) formRef.current?.querySelector<HTMLElement>(`[name="${first}"]`)?.focus();
  };

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (pending || !dirty) return;
    setFormError(null);
    const found = validateBranchForm(form, fields);
    setErrors(found);
    if (Object.keys(found).length) return focusFirst(found);

    setPending(true);
    try {
      const next = await updateBranch(tenantId, branch.id, patch);
      setPending(false);
      setErrors({});
      onSaved(next);
      toast.success(successTitle, { description: next.name });
    } catch (error) {
      setPending(false);
      if (onTenantError(error)) return;
      const code = error instanceof ApiError ? error.code : undefined;
      let server: BranchErrors = fieldErrors(error, (path) =>
        (fields as readonly string[]).includes(path) ? path : undefined,
      );
      if (code === "BRANCH_CODE_TAKEN") {
        server = { code: `${form.code.trim().toUpperCase()} is already used by another branch. Choose a different code.` };
      }
      setErrors(server);
      if (fields.some((f) => server[f])) focusFirst(server);
      else setFormError(errorMessage(error));
    }
  }

  const clearError = (field: BranchField) => {
    if (errors[field]) setErrors((e) => ({ ...e, [field]: undefined }));
  };

  return { errors, formError, pending, dirty, submit, clearError };
}

type SectionProps = {
  branch: Branch;
  form: BranchForm;
  set: <K extends keyof BranchForm>(field: K, value: BranchForm[K]) => void;
  onSaved: (branch: Branch) => void;
  onTenantError: (error: unknown) => boolean;
  tenantId: string;
};

function SaveBar({ pending, dirty, label }: { pending: boolean; dirty: boolean; label: string }) {
  return (
    <div className="mt-6 flex justify-end border-t border-[#edf2f7] pt-4">
      <Button type="submit" pending={pending} pendingLabel="Saving…" disabled={!dirty} className="w-full sm:w-auto">
        {label}
      </Button>
    </div>
  );
}

function OperationalCard({ branch, form, set, onSaved, onTenantError, tenantId }: SectionProps) {
  const formRef = useRef<HTMLFormElement>(null);
  const save = useSectionSave({
    branch,
    form,
    fields: OPERATIONAL_FIELDS,
    tenantId,
    onSaved,
    onTenantError,
    successTitle: "Operational settings saved",
    formRef,
  });
  const text = (field: "serviceChargeRate" | "taxRate") => ({
    name: field,
    value: form[field],
    error: save.errors[field],
    onChange: (event: { target: { value: string } }) => {
      set(field, event.target.value);
      save.clearError(field);
    },
  });

  return (
    <Card title="Operational settings">
      <form ref={formRef} onSubmit={save.submit} noValidate className="flex flex-col gap-5">
        <FormAlert tone="error">{save.formError}</FormAlert>
        <div className="grid grid-cols-1 gap-x-4 gap-y-5 sm:grid-cols-2">
          <TextField label="Service charge" inputMode="decimal" placeholder="0" suffix="%" {...text("serviceChargeRate")} />
          <TextField label="Tax rate" inputMode="decimal" placeholder="0" suffix="%" {...text("taxRate")} />
        </div>
        <p className="-mt-2 text-[13px] text-muted">New rates apply to new orders only. Existing orders keep theirs.</p>
        <div className="flex flex-col gap-3">
          <Switch
            name="qrOrderingEnabled"
            label="QR ordering"
            hint="Guests can order from the QR code on their table."
            checked={form.qrOrderingEnabled}
            onChange={(checked) => set("qrOrderingEnabled", checked)}
          />
          <Switch
            name="qrAutoAccept"
            label="Accept QR orders automatically"
            hint={
              form.qrOrderingEnabled
                ? "QR orders go straight to the kitchen without a cashier accepting them."
                : "Turn on QR ordering first."
            }
            checked={form.qrAutoAccept}
            disabled={!form.qrOrderingEnabled}
            onChange={(checked) => set("qrAutoAccept", checked)}
          />
        </div>
        <SaveBar pending={save.pending} dirty={save.dirty} label="Save operational settings" />
      </form>
    </Card>
  );
}

function DetailsCard({ branch, form, set, onSaved, onTenantError, tenantId }: SectionProps) {
  const formRef = useRef<HTMLFormElement>(null);
  const save = useSectionSave({
    branch,
    form,
    fields: DETAIL_FIELDS,
    tenantId,
    onSaved,
    onTenantError,
    successTitle: "Branch details saved",
    formRef,
  });
  const timeZones = useMemo(() => {
    const options = timeZoneOptions();
    return options.some((o) => o.value === branch.timezone)
      ? options
      : [{ value: branch.timezone, label: branch.timezone.replaceAll("_", " ") }, ...options];
  }, [branch.timezone]);
  const prop = (field: (typeof DETAIL_FIELDS)[number]) => ({
    name: field,
    value: form[field],
    error: save.errors[field],
    onChange: (event: { target: { value: string } }) => {
      set(field, field === "code" ? event.target.value.toUpperCase() : event.target.value);
      save.clearError(field);
    },
  });

  return (
    <Card title="Branch details">
      <form ref={formRef} onSubmit={save.submit} noValidate className="flex flex-col gap-5">
        <FormAlert tone="error">{save.formError}</FormAlert>
        <div className="grid grid-cols-1 gap-x-4 gap-y-5 sm:grid-cols-2">
          <TextField label="Branch name" maxLength={150} required {...prop("name")} />
          <TextField
            label="Branch code"
            autoCapitalize="characters"
            spellCheck={false}
            maxLength={20}
            required
            {...prop("code")}
          />
          <TextField label="Address" autoComplete="street-address" maxLength={300} containerClassName="sm:col-span-2" {...prop("address")} />
          <TextField label="Phone" type="tel" inputMode="tel" maxLength={30} {...prop("phone")} />
          <TextField
            label="Email"
            type="email"
            inputMode="email"
            autoCapitalize="none"
            spellCheck={false}
            maxLength={254}
            {...prop("email")}
          />
          <SelectField
            label="Time zone"
            searchPlaceholder="Search time zones"
            options={timeZones}
            containerClassName="sm:col-span-2"
            helper="Order times and daily reports for this branch use this zone."
            {...prop("timezone")}
          />
        </div>
        <SaveBar pending={save.pending} dirty={save.dirty} label="Save details" />
      </form>
    </Card>
  );
}

/** What a MANAGER sees of the details: the values, no inputs. */
function ReadOnlyDetails({ branch }: { branch: Branch }) {
  const rows: [string, string | null][] = [
    ["Address", branch.address],
    ["Phone", branch.phone],
    ["Email", branch.email],
    ["Time zone", branch.timezone.replaceAll("_", " ")],
  ];
  return (
    <Card title="Branch details">
      <dl className="grid grid-cols-1 gap-x-6 gap-y-4 text-sm sm:grid-cols-2">
        {rows.map(([label, value]) => (
          <div key={label} className="min-w-0">
            <dt className="text-[11px] font-bold uppercase tracking-[0.05em] text-[#94a3b8]">{label}</dt>
            <dd className="mt-1 break-words text-ink">{value || "—"}</dd>
          </div>
        ))}
      </dl>
      <p className="mt-5 text-[13px] text-muted">
        Only the owner can change these. Current rates: service charge {formatRate(branch.serviceChargeRate)}, tax{" "}
        {formatRate(branch.taxRate)}.
      </p>
    </Card>
  );
}

/** Deactivate (with what stops and what stays) or reactivate. OWNER only; nothing is deleted. */
function StatusConfirm({
  open,
  branch,
  tenantId,
  onClose,
  onSaved,
  onTenantError,
}: {
  open: boolean;
  branch: Branch;
  tenantId: string;
  onClose: () => void;
  onSaved: (branch: Branch) => void;
  onTenantError: (error: unknown) => boolean;
}) {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const deactivate = branch.status === "ACTIVE";

  async function confirm() {
    if (pending) return;
    setPending(true);
    setError(null);
    try {
      const next = await updateBranch(tenantId, branch.id, { status: deactivate ? "INACTIVE" : "ACTIVE" });
      setPending(false);
      onSaved(next);
    } catch (e) {
      setPending(false);
      if (onTenantError(e)) return;
      setError(errorMessage(e));
    }
  }

  return (
    <ConfirmDialog
      open={open}
      onClose={onClose}
      onConfirm={() => void confirm()}
      pending={pending}
      error={error}
      destructive={deactivate}
      icon={deactivate ? "alert" : "store"}
      title={deactivate ? `Deactivate ${branch.name}?` : `Reactivate ${branch.name}?`}
      confirmLabel={deactivate ? "Deactivate branch" : "Reactivate branch"}
      pendingLabel={deactivate ? "Deactivating…" : "Reactivating…"}
      cancelLabel={deactivate ? "Keep active" : "Cancel"}
    >
      {deactivate ? (
        <>
          <p>
            <b className="font-semibold text-ink">What stops:</b> the branch is marked inactive and stops taking new
            orders. Orders that are still open must be finished or cancelled first.
          </p>
          <p>
            <b className="font-semibold text-ink">What stays:</b> nothing is removed. Its settings, menu prices, staff
            and order history are kept, and you can reactivate it at any time.
          </p>
        </>
      ) : (
        <p>The branch becomes active again with the settings it had.</p>
      )}
    </ConfirmDialog>
  );
}
