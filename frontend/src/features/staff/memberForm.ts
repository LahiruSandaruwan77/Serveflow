import { diffPatch } from "@/lib/patch";

import { roleHasAllBranches } from "./rules";
import type { Member, UpdateMemberRequest } from "./types";

/* The edit-member sheet (FR-016–FR-018): its values, the PATCH body and the client checks. */

export type MemberForm = Pick<Member, "role" | "allBranches" | "branchIds" | "status">;

export const memberToForm = (m: Member): MemberForm => ({
  role: m.role,
  allBranches: m.allBranches,
  branchIds: [...m.branchIds],
  status: m.status,
});

/** The effective access the form describes: an OWNER always has every branch. */
export const formHasAllBranches = (form: MemberForm) => roleHasAllBranches(form.role) || form.allBranches;

/**
 * Only the changed fields (SRS 5.2). With all branches, `branchIds` is never sent (the server
 * ignores it). A changed branch set is sent without branches that have since been closed: the
 * member may still be assigned to one, but the server refuses inactive ids with `BRANCH_NOT_FOUND`.
 */
export function memberPatch(member: Member, form: MemberForm, activeBranchIds: ReadonlySet<string>): UpdateMemberRequest {
  const all = formHasAllBranches(form);
  const patch: UpdateMemberRequest = diffPatch(
    { role: member.role, allBranches: member.allBranches, branchIds: member.branchIds, status: member.status },
    { role: form.role, allBranches: all, branchIds: all ? member.branchIds : form.branchIds, status: form.status },
  );
  if (patch.branchIds) patch.branchIds = patch.branchIds.filter((id) => activeBranchIds.has(id));
  return patch;
}

export type MemberErrors = { branchIds?: string };

export function validateMemberForm(form: MemberForm, activeBranchIds: ReadonlySet<string>): MemberErrors {
  if (formHasAllBranches(form)) return {};
  return form.branchIds.some((id) => activeBranchIds.has(id))
    ? {}
    : { branchIds: "Choose at least one branch, or give access to all branches." };
}
