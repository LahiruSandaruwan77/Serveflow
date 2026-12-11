"use client";

import { useMemo, useRef, useState, type FormEvent } from "react";

import { Button } from "@/components/ui/Button";
import { Dialog } from "@/components/ui/Dialog";
import { SelectField, TextField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { roleLabels } from "@/features/auth/types";
import type { Branch } from "@/features/branches/api";
import { useTenant } from "@/features/tenant/TenantContext";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors } from "@/lib/api/problem";

import { issueInvitation } from "../api";
import { defaultInvite, inviteBody, validateInvite, type InviteErrors, type InviteForm } from "../inviteForm";
import { assignableRoles, canOfferAllBranches, roleHasAllBranches } from "../rules";
import type { IssuedInvitation } from "../types";
import { BranchAccessField } from "./BranchAccessField";

/*
 * "Invite staff" (FR-015, FR-074, UC-10). Ported from design/demo-ui `DialogLibrary` → "Invite
 * staff" side drawer (email, role, branches; "Managers may invite CASHIER and KITCHEN_STAFF only"),
 * as the app's Dialog: a bottom sheet on phones. Roles and branches on offer come from the rules
 * module; the server checks them again.
 */

const fields = ["email", "role", "branchIds"] as const;

export function InviteDialog({
  open,
  assignable,
  onClose,
  onInvited,
  onBranchesStale,
}: {
  open: boolean;
  /** Active branches the signed-in user may assign. */
  assignable: readonly Branch[];
  onClose: () => void;
  /** The response holds the link: the caller shows it once and keeps it nowhere else. */
  onInvited: (invitation: IssuedInvitation) => void;
  onBranchesStale: () => void;
}) {
  const { tenantId, membership, reportTenantError } = useTenant();
  const [form, setForm] = useState<InviteForm>(() => defaultInvite(membership, assignable));
  const [errors, setErrors] = useState<InviteErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const formRef = useRef<HTMLFormElement>(null);

  const roles = useMemo(
    () => assignableRoles(membership).map((role) => ({ value: role, label: roleLabels[role] })),
    [membership],
  );

  const close = () => {
    if (!pending) onClose();
  };

  const update = (patch: Partial<InviteForm>, field: keyof InviteErrors) => {
    setForm((f) => ({ ...f, ...patch }));
    if (errors[field]) setErrors((e) => ({ ...e, [field]: undefined }));
  };

  const focusFirst = (found: InviteErrors) => {
    const first = fields.find((f) => found[f]);
    if (first) formRef.current?.querySelector<HTMLElement>(`[name="${first}"]`)?.focus();
  };

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (pending) return;
    setFormError(null);
    const found = validateInvite(form, membership);
    setErrors(found);
    if (Object.keys(found).length) return focusFirst(found);

    setPending(true);
    try {
      const issued = await issueInvitation(tenantId, inviteBody(form));
      setPending(false);
      onInvited(issued);
    } catch (error) {
      setPending(false);
      if (reportTenantError(error)) return;
      const code = error instanceof ApiError ? error.code : undefined;
      let server: InviteErrors = fieldErrors(error, (path) =>
        path === "email" || path === "role" ? path : path.startsWith("branchIds") || path === "allBranches" ? "branchIds" : undefined,
      );
      const message = errorMessage(error, "staff");
      if (code === "ALREADY_A_MEMBER" || code === "INVITATION_PENDING") server = { email: message };
      else if (code === "ROLE_NOT_ALLOWED") server = { role: message };
      else if (code === "BRANCH_FORBIDDEN" || code === "BRANCH_NOT_FOUND") {
        server = { branchIds: message };
        if (code === "BRANCH_NOT_FOUND") onBranchesStale();
      }
      setErrors(server);
      if (fields.some((f) => server[f])) focusFirst(server);
      else setFormError(message);
    }
  }

  const forcedAll = roleHasAllBranches(form.role);

  return (
    <Dialog
      open={open}
      onClose={close}
      busy={pending}
      title="Invite staff"
      footer={
        <>
          <Button variant="ghost" onClick={close} disabled={pending}>
            Cancel
          </Button>
          <Button type="submit" form="invite-form" pending={pending} pendingLabel="Creating invitation…">
            Create invitation
          </Button>
        </>
      }
    >
      <form id="invite-form" ref={formRef} onSubmit={submit} noValidate className="flex flex-col gap-5">
        <FormAlert tone="error">{formError}</FormAlert>
        <TextField
          label="Email"
          name="email"
          type="email"
          inputMode="email"
          autoComplete="off"
          autoCapitalize="none"
          spellCheck={false}
          placeholder="cashier@restaurant.lk"
          maxLength={254}
          required
          value={form.email}
          onChange={(e) => update({ email: e.target.value }, "email")}
          error={errors.email}
        />
        <SelectField
          label="Role"
          name="role"
          required
          options={roles}
          value={form.role}
          onChange={(e) => update({ role: e.target.value as InviteForm["role"] }, "role")}
          error={errors.role}
          helper={membership.role === "MANAGER" ? "Managers can invite cashiers and kitchen staff." : undefined}
        />
        <BranchAccessField
          allBranches={form.allBranches}
          onAllBranches={(all) => update({ allBranches: all }, "branchIds")}
          branchIds={form.branchIds}
          onBranchIds={(ids) => update({ branchIds: ids }, "branchIds")}
          assignable={assignable}
          canOfferAll={canOfferAllBranches(membership)}
          forcedAll={forcedAll}
          error={errors.branchIds}
          disabled={pending}
        />
        <p className="text-[13px] text-muted">
          You&apos;ll get a link to share with them. It works once, for 72 hours.
        </p>
      </form>
    </Dialog>
  );
}
