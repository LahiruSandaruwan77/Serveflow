"use client";

import { useCallback, useEffect, useRef, useState } from "react";

import { toast } from "sonner";

import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { SelectField } from "@/components/ui/Field";
import { Pagination } from "@/components/ui/Pagination";
import { StateCard } from "@/components/ui/StateCard";
import { StatusPill } from "@/components/ui/StatusPill";
import { roleLabels } from "@/features/auth/types";
import { useTenant } from "@/features/tenant/TenantContext";
import { ApiError } from "@/lib/api/client";
import { errorMessage } from "@/lib/api/problem";
import { formatDateTime } from "@/lib/timezone";

import { listInvitations, resendInvitation, revokeInvitation } from "../api";
import { branchSummary, invitationChip, invitationDate } from "../display";
import type { Invitation, InvitationStatus, PageResponse } from "../types";
import type { SharedLink } from "./ShareLinkDialog";
import { StaffListSkeleton } from "./StaffSkeleton";

/*
 * Invitations tab (FR-074, BR-036). New, follows design/demo-ui `TableLibrary` with the
 * `BadgeLibrary` invitation chips (Pending, Accepted, Revoked, Expired) and the `DialogLibrary`
 * confirmations. Status is the server's effective status. Resend and Revoke are offered for
 * Pending invitations only; links never appear in this list (only in the share dialog).
 */

type Load =
  | { state: "loading" }
  | { state: "error"; message: string }
  /** `query` is the filters and page this page answers; while it differs, the list is refreshing. */
  | { state: "ready"; page: PageResponse<Invitation>; query: string };

type Action = { kind: "resend" | "revoke"; invitation: Invitation };

/** Codes after which the list is out of date: someone else acted on the invitation. */
const STALE = new Set(["INVITATION_NOT_PENDING", "INVITATION_NOT_FOUND", "INVITATION_OUT_OF_SCOPE"]);

const STATUS_OPTIONS = [
  { value: "", label: "All invitations" },
  { value: "PENDING", label: "Pending" },
  { value: "ACCEPTED", label: "Accepted" },
  { value: "EXPIRED", label: "Expired" },
  { value: "REVOKED", label: "Revoked" },
];

export function InvitationsTab({
  branchNames,
  inviterNames,
  myUserId,
  onShare,
}: {
  branchNames: ReadonlyMap<string, string>;
  /** userId → name, best effort. */
  inviterNames: ReadonlyMap<string, string>;
  myUserId: string;
  onShare: (link: SharedLink) => void;
}) {
  const { tenantId, reportTenantError } = useTenant();
  const [status, setStatus] = useState<InvitationStatus | undefined>(undefined);
  const [page, setPage] = useState(0);
  const [load, setLoad] = useState<Load>({ state: "loading" });
  const [action, setAction] = useState<{ open: boolean; key: number; action?: Action }>({ open: false, key: 0 });
  const request = useRef(0);

  const fetchPage = useCallback(() => {
    const id = ++request.current;
    const query = JSON.stringify({ status, page });
    return listInvitations(tenantId, { status, page }).then(
      (result) => {
        if (id !== request.current) return;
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
  }, [tenantId, status, page, reportTenantError]);

  useEffect(() => {
    void fetchPage();
  }, [fetchPage]);

  const refreshing = load.state === "ready" && load.query !== JSON.stringify({ status, page });

  const inviter = (userId: string) =>
    userId === myUserId ? "You" : (inviterNames.get(userId) ?? "Another owner or manager");

  const open = (kind: Action["kind"], invitation: Invitation) =>
    setAction((a) => ({ open: true, key: a.key + 1, action: { kind, invitation } }));

  const actions = (inv: Invitation, size: "sm" = "sm") =>
    inv.status === "PENDING" && (
      <>
        <Button variant="ghost" size={size} aria-label={`Resend the invitation for ${inv.email}`} onClick={() => open("resend", inv)}>
          Resend
        </Button>
        <Button
          variant="ghost"
          size={size}
          className="text-error hover:bg-[#fef2f2]"
          aria-label={`Revoke the invitation for ${inv.email}`}
          onClick={() => open("revoke", inv)}
        >
          Revoke
        </Button>
      </>
    );

  return (
    <>
      <div className="mb-4 grid grid-cols-1 gap-3 sm:grid-cols-3" role="group" aria-label="Filter invitations">
        <SelectField
          label="Status"
          options={STATUS_OPTIONS}
          value={status ?? ""}
          onChange={(e) => {
            setStatus((e.target.value || undefined) as InvitationStatus | undefined);
            setPage(0);
          }}
        />
      </div>

      {load.state === "loading" && <StaffListSkeleton filters={0} />}

      {load.state === "error" && (
        <StateCard
          icon="alert"
          tone="error"
          title="Invitations could not be loaded"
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
        <StateCard icon="bell" title={status ? `No ${invitationChip(status).label.toLowerCase()} invitations` : "No invitations yet"}>
          {status ? "Try another status." : "Invite someone and their invitation shows here."}
        </StateCard>
      )}

      {load.state === "ready" && load.page.totalElements > 0 && (
        <section
          aria-label="Invitations"
          aria-busy={refreshing || undefined}
          data-busy={refreshing}
          className="overflow-hidden rounded-[14px] border border-line bg-white shadow-card transition-opacity data-[busy=true]:opacity-60"
        >
          <ul className="divide-y divide-[#edf2f7] md:hidden">
            {load.page.items.map((inv) => {
              const chip = invitationChip(inv.status);
              return (
                <li key={inv.id} className="px-4 py-5">
                  <div className="flex items-center justify-between gap-3">
                    <p className="min-w-0 break-all text-[17px] font-semibold tracking-[-0.01em] text-ink">{inv.email}</p>
                    <StatusPill tone={chip.tone} size="sm" dot className="shrink-0">
                      {chip.label}
                    </StatusPill>
                  </div>
                  <p className="mt-1 text-sm text-muted">{invitationDate(inv, formatDateTime)}</p>
                  <dl className="mt-4 grid grid-cols-2 gap-4 text-sm">
                    <Detail label="Role" value={roleLabels[inv.role]} />
                    <Detail label="Branches" value={branchSummary(inv.allBranches, inv.branchIds, branchNames)} />
                    <Detail label="Invited by" value={inviter(inv.invitedBy)} />
                  </dl>
                  {inv.status === "PENDING" && <div className="mt-4 flex gap-2">{actions(inv)}</div>}
                </li>
              );
            })}
          </ul>

          <div className="hidden overflow-x-auto md:block">
            <table className="w-full border-collapse text-left text-sm">
              <caption className="sr-only">Invitations</caption>
              <thead className="bg-surface-2 text-xs font-bold uppercase tracking-[0.03em] text-muted">
                <tr>
                  <th scope="col" className="h-10 px-4 font-bold">Email</th>
                  <th scope="col" className="h-10 px-4 font-bold">Role</th>
                  <th scope="col" className="h-10 px-4 font-bold">Branches</th>
                  <th scope="col" className="h-10 px-4 font-bold">Status</th>
                  <th scope="col" className="hidden h-10 px-4 font-bold lg:table-cell">Date</th>
                  <th scope="col" className="hidden h-10 px-4 font-bold xl:table-cell">Invited by</th>
                  <th scope="col" className="h-10 w-px px-4">
                    <span className="sr-only">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {load.page.items.map((inv) => {
                  const chip = invitationChip(inv.status);
                  return (
                    <tr key={inv.id} className="border-t border-[#edf2f7] transition-colors hover:bg-[#fbfcfe]">
                      <th scope="row" className="max-w-[260px] px-4 py-3 font-semibold text-ink">
                        <span className="block truncate">{inv.email}</span>
                      </th>
                      <td className="whitespace-nowrap px-4 text-[#334155]">{roleLabels[inv.role]}</td>
                      <td className="max-w-[200px] px-4 text-[#334155]">
                        <span className="block truncate">{branchSummary(inv.allBranches, inv.branchIds, branchNames)}</span>
                      </td>
                      <td className="px-4">
                        <StatusPill tone={chip.tone} size="sm" dot>
                          {chip.label}
                        </StatusPill>
                      </td>
                      <td className="hidden whitespace-nowrap px-4 text-muted lg:table-cell">
                        {invitationDate(inv, formatDateTime)}
                      </td>
                      <td className="hidden max-w-[180px] px-4 text-muted xl:table-cell">
                        <span className="block truncate">{inviter(inv.invitedBy)}</span>
                      </td>
                      <td className="whitespace-nowrap px-4 text-right">
                        <span className="inline-flex gap-1">{actions(inv)}</span>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          <Pagination info={load.page} onPage={setPage} disabled={refreshing} label="Invitation pages" />
        </section>
      )}

      {action.action && (
        <InvitationActionConfirm
          key={action.key}
          open={action.open}
          action={action.action}
          onClose={() => setAction((a) => ({ ...a, open: false }))}
          onStale={() => void fetchPage()}
          onDone={(link) => {
            setAction((a) => ({ ...a, open: false }));
            void fetchPage();
            if (link) onShare(link);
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

/** Resend (new link, old one stops working) or revoke (BR-036), after a confirmation. */
function InvitationActionConfirm({
  open,
  action,
  onClose,
  onStale,
  onDone,
}: {
  open: boolean;
  action: Action;
  onClose: () => void;
  onStale: () => void;
  /** With the new link after a resend. */
  onDone: (link?: SharedLink) => void;
}) {
  const { tenantId, reportTenantError } = useTenant();
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const { kind, invitation } = action;
  const resend = kind === "resend";

  async function confirm() {
    if (pending) return;
    setPending(true);
    setError(null);
    try {
      if (resend) {
        const issued = await resendInvitation(tenantId, invitation.id);
        setPending(false);
        onDone({
          url: issued.inviteUrl,
          expiresAt: issued.expiresAt,
          title: "New invitation link",
          recipient: issued.email,
          summary: "New link created. The old link no longer works; the new one works once, for 72 hours.",
        });
      } else {
        await revokeInvitation(tenantId, invitation.id);
        setPending(false);
        toast.success("Invitation revoked", { description: invitation.email });
        onDone();
      }
    } catch (e) {
      setPending(false);
      if (reportTenantError(e)) return;
      const code = e instanceof ApiError ? e.code : undefined;
      if (code && STALE.has(code)) onStale();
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
      destructive={!resend}
      icon={resend ? "refresh" : "alert"}
      title={resend ? `Send a new link to ${invitation.email}?` : `Revoke the invitation for ${invitation.email}?`}
      confirmLabel={resend ? "Create new link" : "Revoke invitation"}
      pendingLabel={resend ? "Creating link…" : "Revoking…"}
      cancelLabel={resend ? "Cancel" : "Keep invitation"}
    >
      {resend ? (
        <p>The current link stops working. You get a new link to share, valid for 72 hours, with the same role and branches.</p>
      ) : (
        <p>The link stops working and they can&apos;t join with it. You can invite them again later.</p>
      )}
    </ConfirmDialog>
  );
}
