"use client";

import { Checkbox } from "@/components/ui/Checkbox";
import { Icon } from "@/components/ui/Icon";
import { Switch } from "@/components/ui/Switch";
import type { Branch } from "@/features/branches/api";

/**
 * Branch access for an invitation or a member (FR-017, BR-004): an "All branches" switch, else a
 * checklist of the branches the signed-in user may assign. New, follows design/demo-ui
 * `FormLibrary` selection controls (`.ds-switch`, `.ds-check`). An OWNER always has every branch;
 * a MANAGER without all branches can't offer it (SRS 2.5).
 */
export function BranchAccessField({
  allBranches,
  onAllBranches,
  branchIds,
  onBranchIds,
  assignable,
  canOfferAll,
  forcedAll,
  closedNames = [],
  error,
  disabled = false,
}: {
  allBranches: boolean;
  onAllBranches: (all: boolean) => void;
  branchIds: readonly string[];
  onBranchIds: (ids: string[]) => void;
  /** Active branches the signed-in user may assign. */
  assignable: readonly Branch[];
  canOfferAll: boolean;
  /** The role always has every branch (OWNER). */
  forcedAll: boolean;
  /** Closed branches the member is still assigned to. */
  closedNames?: readonly string[];
  error?: string;
  disabled?: boolean;
}) {
  const all = forcedAll || allBranches;
  const toggle = (id: string, checked: boolean) =>
    onBranchIds(checked ? [...branchIds, id] : branchIds.filter((b) => b !== id));

  return (
    <fieldset className="flex min-w-0 flex-col gap-3" aria-describedby={error ? "branch-access-error" : undefined}>
      <legend className="mb-1.5 text-[13px] font-semibold text-ink">
        Branch access
        <b className="font-semibold text-error" aria-hidden>
          {" "}
          *
        </b>
      </legend>
      {(canOfferAll || forcedAll) && (
        <Switch
          name="allBranches"
          label="All branches"
          checked={all}
          disabled={disabled || forcedAll}
          hint={forcedAll ? "Owners always have access to every branch." : "Includes branches added later."}
          onChange={onAllBranches}
        />
      )}
      {!all && (
        <>
          {assignable.length === 0 ? (
            <p className="rounded-control border border-dashed border-line bg-surface-2 px-3 py-2.5 text-[13px] text-muted">
              There are no active branches you can assign.
            </p>
          ) : (
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-2" data-field="branchIds">
              {assignable.map((b) => (
                <Checkbox
                  key={b.id}
                  name="branchIds"
                  value={b.id}
                  label={b.name}
                  hint={b.code}
                  checked={branchIds.includes(b.id)}
                  disabled={disabled}
                  onChange={(checked) => toggle(b.id, checked)}
                />
              ))}
            </div>
          )}
          {closedNames.length > 0 && (
            <p className="text-[13px] text-muted">
              Also assigned to {closedNames.length === 1 ? "a closed branch" : "closed branches"}: {closedNames.join(", ")}.
              Changing the branches removes {closedNames.length === 1 ? "it" : "them"}.
            </p>
          )}
        </>
      )}
      {error && (
        <p id="branch-access-error" className="flex items-start gap-1.5 text-[13px] text-error">
          <Icon name="alert" size={14} className="mt-0.5" />
          <span>{error}</span>
        </p>
      )}
    </fieldset>
  );
}
