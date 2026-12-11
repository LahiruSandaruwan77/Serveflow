"use client";

import { useCallback, useEffect, useMemo, useRef, useState, type KeyboardEvent } from "react";

import { toast } from "sonner";

import { Button } from "@/components/ui/Button";
import { Fab } from "@/components/ui/Fab";
import { PageHeader } from "@/components/ui/PageHeader";
import { StateCard } from "@/components/ui/StateCard";
import { listBranches, type Branch } from "@/features/branches/api";
import { useTenant } from "@/features/tenant/TenantContext";
import { errorMessage } from "@/lib/api/problem";
import { cn } from "@/lib/cn";

import { listMembers } from "../api";
import { assignableBranches, canManageStaff } from "../rules";
import type { IssuedInvitation } from "../types";
import { InvitationsTab } from "./InvitationsTab";
import { InviteDialog } from "./InviteDialog";
import { MembersTab } from "./MembersTab";
import { ShareLinkDialog, useShareLink, type SharedLink } from "./ShareLinkDialog";
import { StaffSkeleton } from "./StaffSkeleton";

/*
 * `/t/{tenantId}/staff` (FR-015–FR-019, FR-074, FR-075, UC-10, SRS 2.5). OWNER and MANAGER. New,
 * follows design/demo-ui `NavigationLibrary` underline tabs (`.underline-tabs`) over two
 * `TableLibrary` lists; "Staff Management" and "Invitations" are `DashboardSidebar` entries without
 * drawn screens. The server filters a manager's lists and checks every change.
 */

export type StaffTab = "members" | "invitations";

type BranchLoad = { state: "loading" } | { state: "error"; message: string } | { state: "ready"; branches: Branch[] };

const TABS: { id: StaffTab; label: string }[] = [
  { id: "members", label: "Members" },
  { id: "invitations", label: "Invitations" },
];

export function StaffPage({ initialTab = "members" }: { initialTab?: StaffTab }) {
  const { membership } = useTenant();
  if (!canManageStaff(membership.role)) {
    return (
      <>
        <PageHeader title="Staff" />
        <StateCard icon="lock" tone="warning" title="Only owners and managers can manage staff">
          Ask your manager or the restaurant owner if your access needs to change.
        </StateCard>
      </>
    );
  }
  return <StaffManager initialTab={initialTab} />;
}

function StaffManager({ initialTab }: { initialTab: StaffTab }) {
  const { tenantId, membership, me, reportTenantError } = useTenant();
  const [tab, setTab] = useState<StaffTab>(initialTab);
  const [branchLoad, setBranchLoad] = useState<BranchLoad>({ state: "loading" });
  const [inviterNames, setInviterNames] = useState<ReadonlyMap<string, string>>(new Map());
  const [invite, setInvite] = useState({ open: false, key: 0 });
  // Bumped to make the invitations list load again (after an invite from the header).
  const [invitationsVersion, setInvitationsVersion] = useState(0);
  const share = useShareLink();
  const tabRefs = useRef<Record<StaffTab, HTMLButtonElement | null>>({ members: null, invitations: null });

  const fetchBranches = useCallback(
    () =>
      listBranches(tenantId).then(
        (branches) => setBranchLoad({ state: "ready", branches }),
        (error: unknown) => {
          if (!reportTenantError(error)) setBranchLoad({ state: "error", message: errorMessage(error) });
        },
      ),
    [tenantId, reportTenantError],
  );

  useEffect(() => {
    void fetchBranches();
  }, [fetchBranches]);

  // Names for "Invited by". Best effort: the first 100 members the caller may see; a manager's
  // list leaves out owners and managers, so some inviters show without a name.
  useEffect(() => {
    let current = true;
    listMembers(tenantId, { size: 100 }).then(
      (page) => {
        if (current) setInviterNames(new Map(page.items.map((m) => [m.userId, m.fullName])));
      },
      () => undefined,
    );
    return () => {
      current = false;
    };
  }, [tenantId]);

  const branches = useMemo(() => (branchLoad.state === "ready" ? branchLoad.branches : []), [branchLoad]);
  const branchNames = useMemo(() => new Map(branches.map((b) => [b.id, b.name])), [branches]);
  const assignable = useMemo(() => assignableBranches(membership, branches), [membership, branches]);

  const showLink = (link: SharedLink) => share.show(link);

  const onInvited = (issued: IssuedInvitation) => {
    setInvite((i) => ({ ...i, open: false }));
    setTab("invitations");
    setInvitationsVersion((v) => v + 1);
    toast.success("Invitation created", { description: issued.email });
    showLink({
      url: issued.inviteUrl,
      expiresAt: issued.expiresAt,
      title: "Invitation link",
      recipient: issued.email,
      summary: "Invitation created. The link works once, for 72 hours.",
    });
  };

  const openInvite = () => setInvite((i) => ({ open: true, key: i.key + 1 }));

  if (branchLoad.state === "loading") return <StaffSkeleton />;
  if (branchLoad.state === "error") {
    return (
      <>
        <PageHeader title="Staff" />
        <StateCard
          icon="alert"
          tone="error"
          title="Staff could not be loaded"
          actions={
            <Button
              variant="outline"
              icon="refresh"
              onClick={() => {
                setBranchLoad({ state: "loading" });
                void fetchBranches();
              }}
            >
              Try again
            </Button>
          }
        >
          {branchLoad.message} Your data has not been changed.
        </StateCard>
      </>
    );
  }

  const onTabKey = (event: KeyboardEvent<HTMLButtonElement>) => {
    if (event.key !== "ArrowLeft" && event.key !== "ArrowRight" && event.key !== "Home" && event.key !== "End") return;
    event.preventDefault();
    const index = TABS.findIndex((t) => t.id === tab);
    const next =
      event.key === "Home"
        ? 0
        : event.key === "End"
          ? TABS.length - 1
          : (index + (event.key === "ArrowRight" ? 1 : -1) + TABS.length) % TABS.length;
    setTab(TABS[next].id);
    tabRefs.current[TABS[next].id]?.focus();
  };

  return (
    <>
      <PageHeader
        title="Staff"
        actions={
          <Button icon="plus" onClick={openInvite} className="compact:hidden">
            Invite staff
          </Button>
        }
      />
      <Fab icon="plus" onClick={openInvite}>
        Invite staff
      </Fab>

      <div role="tablist" aria-label="Staff" className="mb-5 flex gap-6 border-b border-line">
        {TABS.map((t) => (
          <button
            key={t.id}
            ref={(el) => {
              tabRefs.current[t.id] = el;
            }}
            type="button"
            role="tab"
            id={`staff-tab-${t.id}`}
            aria-selected={tab === t.id}
            aria-controls={`staff-panel-${t.id}`}
            tabIndex={tab === t.id ? 0 : -1}
            onClick={() => setTab(t.id)}
            onKeyDown={onTabKey}
            className={cn(
              "-mb-px min-h-11 border-b-2 px-1 text-sm transition-colors focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30",
              tab === t.id
                ? "border-brand font-bold text-brand"
                : "border-transparent font-medium text-muted hover:text-ink",
            )}
          >
            {t.label}
          </button>
        ))}
      </div>

      <div
        role="tabpanel"
        id={`staff-panel-${tab}`}
        aria-labelledby={`staff-tab-${tab}`}
        className="compact:mb-24"
      >
        {tab === "members" ? (
          <MembersTab
            branches={branches}
            branchNames={branchNames}
            assignable={assignable}
            myUserId={me.id}
            onBranchesStale={() => void fetchBranches()}
            onShare={showLink}
          />
        ) : (
          <InvitationsTab
            key={invitationsVersion}
            branchNames={branchNames}
            inviterNames={inviterNames}
            myUserId={me.id}
            onShare={showLink}
          />
        )}
      </div>

      <InviteDialog
        key={invite.key}
        open={invite.open}
        assignable={assignable}
        onClose={() => setInvite((i) => ({ ...i, open: false }))}
        onInvited={onInvited}
        onBranchesStale={() => void fetchBranches()}
      />

      <ShareLinkDialog link={share.link} open={share.open} onClose={share.close} />
    </>
  );
}
