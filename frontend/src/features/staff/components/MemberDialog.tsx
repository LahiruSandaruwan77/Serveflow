"use client";

import { useMemo, useRef, useState, type FormEvent } from "react";

import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { Dialog } from "@/components/ui/Dialog";
import { SelectField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { Switch } from "@/components/ui/Switch";
import { roleLabels } from "@/features/auth/types";
import type { Branch } from "@/features/branches/api";
import { useTenant } from "@/features/tenant/TenantContext";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors } from "@/lib/api/problem";
import { isEmptyPatch } from "@/lib/patch";

import { updateMember } from "../api";
import { formHasAllBranches, memberPatch, memberToForm, validateMemberForm, type MemberForm } from "../memberForm";
import { assignableRoles, canOfferAllBranches, roleHasAllBranches } from "../rules";
import type { Member } from "../types";
import { BranchAccessField } from "./BranchAccessField";

/*
 * Edit a member (FR-016–FR-018): role, branch access and active state. New, follows design/demo-ui
 * `DialogLibrary` form modal and its destructive confirmation (the Auth board lists "Edit role",
 * "Assign branches" and "Deactivate staff" without drawing them). Only changed fields are sent;
 * the choices come from the rules module. Nothing is deleted.
 */

type Errors = { role?: string; branchIds?: string };

/** Codes after which the list may be out of date: another admin may have changed things. */
const STALE_CODES = new Set([
  "LAST_OWNER",
  "CANNOT_MODIFY_SELF",
  "MEMBER_OUT_OF_SCOPE",
  "MEMBER_NOT_FOUND",
  "ROLE_NOT_ALLOWED",
  "BRANCH_FORBIDDEN",
  "BRANCH_NOT_FOUND",
  "BRANCH_ASSIGNMENT_REQUIRED",
  "USER_ACCOUNT_INACTIVE",
]);

export function MemberDialog({
  open,
  member,
  branches,
  assignable,
  onClose,
  onSaved,
  onStale,
  onBranchesStale,
}: {
  open: boolean;
  member: Member;
  /** Every branch the caller can see, for the names of closed ones the member still has. */
  branches: readonly Branch[];
  /** Active branches the caller may assign. */
  assignable: readonly Branch[];
  onClose: () => void;
  onSaved: (member: Member) => void;
  /** Reload the members list. */
  onStale: () => void;
  onBranchesStale: () => void;
}) {
  const { tenantId, membership, reportTenantError } = useTenant();
  const [form, setForm] = useState<MemberForm>(() => memberToForm(member));
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [confirmError, setConfirmError] = useState<string | null>(null);
  const formRef = useRef<HTMLFormElement>(null);

  const activeIds = useMemo(
    () => new Set(branches.filter((b) => b.status === "ACTIVE").map((b) => b.id)),
    [branches],
  );
  const closedNames = useMemo(
    () =>
      member.allBranches
        ? []
        : member.branchIds
            .filter((id) => !activeIds.has(id))
            .map((id) => branches.find((b) => b.id === id)?.name ?? "a branch you can't see"),
    [member, branches, activeIds],
  );
  const roles = useMemo(() => {
    const allowed = assignableRoles(membership);
    // Keep the member's current role selectable even if the caller couldn't give it.
    const list = allowed.includes(member.role) ? allowed : [member.role, ...allowed];
    return list.map((role) => ({ value: role, label: roleLabels[role] }));
  }, [membership, member.role]);

  const patch = memberPatch(member, form, activeIds);
  const unchanged = isEmptyPatch(patch);
  const statusChange = patch.status !== undefined;
  const busy = pending || confirming;

  const close = () => {
    if (!busy) onClose();
  };

  const update = (next: Partial<MemberForm>, field?: keyof Errors) => {
    setForm((f) => ({ ...f, ...next }));
    if (field && errors[field]) setErrors((e) => ({ ...e, [field]: undefined }));
  };

  async function save(): Promise<boolean> {
    setPending(true);
    try {
      const saved = await updateMember(tenantId, member.membershipId, patch);
      setPending(false);
      onSaved(saved);
      return true;
    } catch (error) {
      setPending(false);
      if (reportTenantError(error)) return false;
      const code = error instanceof ApiError ? error.code : undefined;
      const message = errorMessage(error, "staff");
      if (code && STALE_CODES.has(code)) onStale();
      if (code === "BRANCH_NOT_FOUND") onBranchesStale();
      let server: Errors = fieldErrors(error, (path) =>
        path === "role" ? "role" : path.startsWith("branchIds") || path === "allBranches" ? "branchIds" : undefined,
      );
      if (code === "ROLE_NOT_ALLOWED") server = { role: message };
      else if (code === "BRANCH_ASSIGNMENT_REQUIRED" || code === "BRANCH_NOT_FOUND" || code === "BRANCH_FORBIDDEN") {
        server = { branchIds: message };
      }
      setErrors(server);
      if (server.role || server.branchIds) {
        formRef.current?.querySelector<HTMLElement>(`[name="${server.role ? "role" : "branchIds"}"]`)?.focus();
        return true; // the confirmation, if open, gives way to the field error
      }
      setFormError(message);
      setConfirmError(message);
      return false;
    }
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (busy || unchanged) return;
    setFormError(null);
    const found = validateMemberForm(form, activeIds);
    setErrors(found);
    if (found.branchIds) {
      formRef.current?.querySelector<HTMLElement>('[name="branchIds"], [name="allBranches"]')?.focus();
      return;
    }
    if (statusChange) {
      setConfirmError(null);
      setConfirming(true);
      return;
    }
    await save();
  }

  async function confirmStatus() {
    if (pending) return;
    setConfirmError(null);
    if (await save()) setConfirming(false);
  }

  const deactivating = form.status === "INACTIVE";

  return (
    <>
      <Dialog
        open={open}
        onClose={close}
        busy={busy}
        eyebrow={member.email}
        title={member.fullName}
        footer={
          <>
            <Button variant="ghost" onClick={close} disabled={busy}>
              Cancel
            </Button>
            <Button
              type="submit"
              form="member-form"
              pending={pending && !confirming}
              pendingLabel="Saving…"
              disabled={unchanged || confirming}
            >
              Save changes
            </Button>
          </>
        }
      >
        <form id="member-form" ref={formRef} onSubmit={submit} noValidate className="flex flex-col gap-5">
          <FormAlert tone="error">{formError}</FormAlert>
          <SelectField
            label="Role"
            name="role"
            options={roles}
            value={form.role}
            onChange={(e) => update({ role: e.target.value as MemberForm["role"] }, "role")}
            error={errors.role}
          />
          <BranchAccessField
            allBranches={form.allBranches}
            onAllBranches={(all) => update({ allBranches: all }, "branchIds")}
            branchIds={form.branchIds}
            onBranchIds={(ids) => update({ branchIds: ids }, "branchIds")}
            assignable={assignable}
            canOfferAll={canOfferAllBranches(membership)}
            forcedAll={roleHasAllBranches(form.role)}
            closedNames={formHasAllBranches(form) ? [] : closedNames}
            error={errors.branchIds}
            disabled={busy}
          />
          <Switch
            name="status"
            label="Active"
            checked={form.status === "ACTIVE"}
            disabled={busy}
            hint={
              form.status === "ACTIVE"
                ? "Turn off to remove their access to this restaurant. Nothing is removed."
                : "Turn on to give them access again."
            }
            onChange={(checked) => update({ status: checked ? "ACTIVE" : "INACTIVE" })}
          />
        </form>
      </Dialog>

      <ConfirmDialog
        open={confirming}
        onClose={() => {
          if (!pending) setConfirming(false);
        }}
        onConfirm={() => void confirmStatus()}
        pending={pending}
        error={confirmError}
        destructive={deactivating}
        icon={deactivating ? "alert" : "user"}
        title={deactivating ? `Deactivate ${member.fullName}?` : `Reactivate ${member.fullName}?`}
        confirmLabel={deactivating ? "Deactivate" : "Reactivate"}
        pendingLabel={deactivating ? "Deactivating…" : "Reactivating…"}
        cancelLabel={deactivating ? "Keep active" : "Cancel"}
      >
        {deactivating ? (
          <>
            <p>
              <b className="font-semibold text-ink">What stops:</b> they can no longer open this restaurant, from their
              next action on.
            </p>
            <p>
              <b className="font-semibold text-ink">What stays:</b> their account, their access to other restaurants
              and their order history. You can reactivate them at any time.
            </p>
          </>
        ) : (
          <p>They can open this restaurant again with the role and branches shown in the form.</p>
        )}
      </ConfirmDialog>
    </>
  );
}
