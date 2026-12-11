"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";

import { toast } from "sonner";

import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { SelectField } from "@/components/ui/Field";
import { Pagination } from "@/components/ui/Pagination";
import { StateCard } from "@/components/ui/StateCard";
import { StatusPill } from "@/components/ui/StatusPill";
import { roleLabels, type TenantRole } from "@/features/auth/types";
import type { Branch } from "@/features/branches/api";
import { useTenant } from "@/features/tenant/TenantContext";
import { ApiError } from "@/lib/api/client";
import { errorMessage } from "@/lib/api/problem";
import { formatDateTime } from "@/lib/timezone";

import { createResetLink, listMembers } from "../api";
import { branchSummary, memberChip } from "../display";
import { ALL_ROLES, canManageMember } from "../rules";
import type { Member, MemberFilters, MemberStatus, PageResponse } from "../types";
import { MemberDialog } from "./MemberDialog";
import type { SharedLink } from "./ShareLinkDialog";
import { StaffListSkeleton } from "./StaffSkeleton";

/*
 * Members tab (FR-016–FR-019, FR-075). New, follows design/demo-ui `TableLibrary` ("Staff table":
 * Name · Role · Branches · Status, toolbar filters, `.ds-pagination` footer) and the branches
 * page's card rows on phones. Inactive members are listed and tagged. A manager's list comes
 * from the server already limited to the people they may manage.
 */

type Load =
  | { state: "loading" }
  | { state: "error"; message: string }
  /** `query` is the filters and page this page answers; while it differs, the list is refreshing. */
  | { state: "ready"; page: PageResponse<Member>; query: string };

const RESET_STALE = new Set(["MEMBER_NOT_FOUND", "MEMBER_OUT_OF_SCOPE", "MEMBER_NOT_ACTIVE", "CANNOT_MODIFY_SELF"]);

export function MembersTab({
  branches,
  branchNames,
  assignable,
  myUserId,
  onBranchesStale,
  onShare,
}: {
  branches: readonly Branch[];
  branchNames: ReadonlyMap<string, string>;
  assignable: readonly Branch[];
  myUserId: string;
  onBranchesStale: () => void;
  onShare: (link: SharedLink) => void;
}) {
  const { tenantId, membership, reportTenantError } = useTenant();
  const [filters, setFilters] = useState<MemberFilters>({});
  const [page, setPage] = useState(0);
  const [load, setLoad] = useState<Load>({ state: "loading" });
  const [editor, setEditor] = useState<{ open: boolean; key: number; member?: Member }>({ open: false, key: 0 });
  const [resetFor, setResetFor] = useState<{ open: boolean; key: number; member?: Member }>({ open: false, key: 0 });
  const [highlight, setHighlight] = useState<string | null>(null);
  const request = useRef(0);

  const fetchPage = useCallback(() => {
    const id = ++request.current;
    const query = JSON.stringify({ ...filters, page });
    return listMembers(tenantId, { ...filters, page }).then(
      (result) => {
        if (id !== request.current) return;
        // A page past the end (e.g. after a filter change elsewhere): go to the last one.
        if (result.items.length === 0 && result.page > 0 && result.totalPages > 0) {
          setPage(result.totalPages - 1);
          return;
        }
        setLoad({ state: "ready", page: result, query });
      },
      (error: unknown) => {
        if (id !== request.current) return;
        if (!reportTenantError(error)) setLoad({ state: "error", message: errorMessage(error, "staff") });
      },
    );
  }, [tenantId, filters, page, reportTenantError]);

  useEffect(() => {
    void fetchPage();
  }, [fetchPage]);

  const refreshing = load.state === "ready" && load.query !== JSON.stringify({ ...filters, page });

  const setFilter = (next: MemberFilters) => {
    setFilters((f) => ({ ...f, ...next }));
    setPage(0);
  };
  const filtered = Boolean(filters.role || filters.status || filters.branchId);

  const roleOptions = useMemo(
    () => [{ value: "", label: "All roles" }, ...ALL_ROLES.map((r) => ({ value: r, label: roleLabels[r] }))],
    [],
  );
  const branchOptions = useMemo(
    () => [
      { value: "", label: "All branches" },
      ...branches.map((b) => ({ value: b.id, label: b.status === "ACTIVE" ? b.name : `${b.name} (inactive)` })),
    ],
    [branches],
  );

  const can = (m: Member) => canManageMember(membership, m, myUserId);

  return (
    <>
      <div className="mb-4 grid grid-cols-1 gap-3 sm:grid-cols-3" aria-label="Filter members" role="group">
        <SelectField
          label="Role"
          options={roleOptions}
          value={filters.role ?? ""}
          onChange={(e) => setFilter({ role: (e.target.value || undefined) as TenantRole | undefined })}
        />
        <SelectField
          label="Status"
          options={[
            { value: "", label: "Active and inactive" },
            { value: "ACTIVE", label: "Active" },
            { value: "INACTIVE", label: "Inactive" },
          ]}
          value={filters.status ?? ""}
          onChange={(e) => setFilter({ status: (e.target.value || undefined) as MemberStatus | undefined })}
        />
        <SelectField
          label="Branch"
          searchPlaceholder="Search branches"
          options={branchOptions}
          value={filters.branchId ?? ""}
          onChange={(e) => setFilter({ branchId: e.target.value || undefined })}
        />
      </div>

      {load.state === "loading" && <StaffListSkeleton filters={0} />}

      {load.state === "error" && (
        <StateCard
          icon="alert"
          tone="error"
          title="Members could not be loaded"
          actions={
            <Button
              variant="outline"
              icon="refresh"
              onClick={() => {
                setLoad({ state: "loading" });
                void fetchPage();
              }}
            >
              Try again
            </Button>
          }
        >
          {load.message} Your data has not been changed.
        </StateCard>
      )}

      {load.state === "ready" && load.page.totalElements === 0 && (
        <StateCard
          icon="user"
          title={filtered ? "No one matches these filters" : "No team members to show"}
          actions={
            filtered && (
              <Button variant="outline" onClick={() => setFilter({ role: undefined, status: undefined, branchId: undefined })}>
                Clear filters
              </Button>
            )
          }
        >
          {filtered ? "Try another role, status or branch." : "Invite someone to add them to your team."}
        </StateCard>
      )}

      {load.state === "ready" && load.page.totalElements > 0 && (
        <section
          aria-label="Members"
          aria-busy={refreshing || undefined}
          className="overflow-hidden rounded-[14px] border border-line bg-white shadow-card transition-opacity data-[busy=true]:opacity-60"
          data-busy={refreshing}
        >
          {/* Phones and small tablets: card rows. */}
          <ul className="divide-y divide-[#edf2f7] md:hidden">
            {load.page.items.map((m) => (
              <li key={m.membershipId} className={m.membershipId === highlight ? "bg-[#f8fbff] px-4 py-5" : "px-4 py-5"}>
                <div className="flex items-center justify-between gap-3">
                  <p className="min-w-0 truncate text-[17px] font-semibold tracking-[-0.01em] text-ink">{m.fullName}</p>
                  <MemberStatus member={m} me={m.userId === myUserId} />
                </div>
                <p className="mt-1 truncate text-sm text-muted">{m.email}</p>
                <dl className="mt-4 grid grid-cols-2 gap-4 text-sm">
                  <Detail label="Role" value={roleLabels[m.role]} />
                  <Detail label="Branches" value={branchSummary(m.allBranches, m.branchIds, branchNames)} />
                  <Detail label="Last login" value={m.lastLoginAt ? formatDateTime(m.lastLoginAt) : "Never"} />
                </dl>
                {can(m) && (
                  <div className="mt-4 flex gap-2">
                    <Button variant="outline" size="sm" onClick={() => setEditor((e) => ({ open: true, key: e.key + 1, member: m }))}>
                      Edit
                    </Button>
                    {m.status === "ACTIVE" && (
                      <Button variant="ghost" size="sm" onClick={() => setResetFor((r) => ({ open: true, key: r.key + 1, member: m }))}>
                        Reset link
                      </Button>
                    )}
                  </div>
                )}
              </li>
            ))}
          </ul>

          {/* Tablet and desktop: the data table. */}
          <div className="hidden overflow-x-auto md:block">
            <table className="w-full border-collapse text-left text-sm">
              <caption className="sr-only">Members</caption>
              <thead className="bg-surface-2 text-xs font-bold uppercase tracking-[0.03em] text-muted">
                <tr>
                  <th scope="col" className="h-10 px-4 font-bold">Name</th>
                  <th scope="col" className="h-10 px-4 font-bold">Role</th>
                  <th scope="col" className="h-10 px-4 font-bold">Branches</th>
                  <th scope="col" className="h-10 px-4 font-bold">Status</th>
                  <th scope="col" className="hidden h-10 px-4 font-bold lg:table-cell">Last login</th>
                  <th scope="col" className="h-10 w-px px-4">
                    <span className="sr-only">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {load.page.items.map((m) => (
                  <tr
                    key={m.membershipId}
                    className={`border-t border-[#edf2f7] transition-colors ${m.membershipId === highlight ? "bg-[#f8fbff]" : "hover:bg-[#fbfcfe]"}`}
                  >
                    <th scope="row" className="max-w-[280px] px-4 py-3 font-normal">
                      <span className="block truncate font-semibold text-ink">{m.fullName}</span>
                      <span className="block truncate text-[13px] text-muted">{m.email}</span>
                    </th>
                    <td className="whitespace-nowrap px-4 text-[#334155]">{roleLabels[m.role]}</td>
                    <td className="max-w-[220px] px-4 text-[#334155]">
                      <span className="block truncate">{branchSummary(m.allBranches, m.branchIds, branchNames)}</span>
                    </td>
                    <td className="px-4">
                      <MemberStatus member={m} me={m.userId === myUserId} />
                    </td>
                    <td className="hidden whitespace-nowrap px-4 text-muted lg:table-cell">
                      {m.lastLoginAt ? formatDateTime(m.lastLoginAt) : "Never"}
                    </td>
                    <td className="whitespace-nowrap px-4 text-right">
                      {can(m) && (
                        <span className="inline-flex gap-1">
                          <Button
                            variant="ghost"
                            size="sm"
                            aria-label={`Edit ${m.fullName}`}
                            onClick={() => setEditor((e) => ({ open: true, key: e.key + 1, member: m }))}
                          >
                            Edit
                          </Button>
                          {m.status === "ACTIVE" && (
                            <Button
                              variant="ghost"
                              size="sm"
                              aria-label={`Create a reset link for ${m.fullName}`}
                              onClick={() => setResetFor((r) => ({ open: true, key: r.key + 1, member: m }))}
                            >
                              Reset link
                            </Button>
                          )}
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <Pagination info={load.page} onPage={setPage} disabled={refreshing} label="Member pages" />
        </section>
      )}

      {editor.member && (
        <MemberDialog
          key={editor.key}
          open={editor.open}
          member={editor.member}
          branches={branches}
          assignable={assignable}
          onClose={() => setEditor((e) => ({ ...e, open: false }))}
          onSaved={(saved) => {
            setEditor((e) => ({ ...e, open: false }));
            setHighlight(saved.membershipId);
            toast.success("Changes saved", { description: saved.fullName });
            void fetchPage();
          }}
          onStale={() => void fetchPage()}
          onBranchesStale={onBranchesStale}
        />
      )}

      {resetFor.member && (
        <ResetLinkConfirm
          key={resetFor.key}
          open={resetFor.open}
          member={resetFor.member}
          onClose={() => setResetFor((r) => ({ ...r, open: false }))}
          onStale={() => void fetchPage()}
          onIssued={(link) => {
            setResetFor((r) => ({ ...r, open: false }));
            onShare(link);
          }}
        />
      )}
    </>
  );
}

function Detail({ label, value }: { label: string; value: string }) {
  return (
    <div className="min-w-0">
      <dt className="text-[11px] font-bold uppercase tracking-[0.05em] text-[#94a3b8]">{label}</dt>
      <dd className="mt-0.5 truncate text-ink">{value}</dd>
    </div>
  );
}

function MemberStatus({ member, me }: { member: Member; me: boolean }) {
  const chip = memberChip(member.status);
  return (
    <span className="flex shrink-0 items-center gap-1.5">
      {me && (
        <StatusPill tone="blue" size="sm">
          You
        </StatusPill>
      )}
      <StatusPill tone={chip.tone} size="sm" dot>
        {chip.label}
      </StatusPill>
    </span>
  );
}

/** "Create reset link" (FR-075): confirm, issue, then hand the link to the share dialog. */
function ResetLinkConfirm({
  open,
  member,
  onClose,
  onStale,
  onIssued,
}: {
  open: boolean;
  member: Member;
  onClose: () => void;
  onStale: () => void;
  onIssued: (link: SharedLink) => void;
}) {
  const { tenantId, reportTenantError } = useTenant();
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function confirm() {
    if (pending) return;
    setPending(true);
    setError(null);
    try {
      const link = await createResetLink(tenantId, member.membershipId);
      setPending(false);
      onIssued({
        url: link.resetUrl,
        expiresAt: link.expiresAt,
        title: "Password reset link",
        recipient: member.fullName,
        summary: "Reset link created. It works once, for 24 hours.",
      });
    } catch (e) {
      setPending(false);
      if (reportTenantError(e)) return;
      const code = e instanceof ApiError ? e.code : undefined;
      if (code && RESET_STALE.has(code)) onStale();
      setError(errorMessage(e, "staff"));
    }
  }

  return (
    <ConfirmDialog
      open={open}
      onClose={onClose}
      onConfirm={() => void confirm()}
      pending={pending}
      error={error}
      icon="lock"
      title={`Create a reset link for ${member.fullName}?`}
      confirmLabel="Create reset link"
      pendingLabel="Creating link…"
    >
      <p>They use the link to set a new password. It works once, for 24 hours, and signs them out everywhere.</p>
      <p>Any earlier reset link for them stops working.</p>
    </ConfirmDialog>
  );
}
