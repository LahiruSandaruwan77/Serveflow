"use client";

import { useCallback, useEffect, useState } from "react";

import { toast } from "sonner";

import { Button } from "@/components/ui/Button";
import { PageHeader } from "@/components/ui/PageHeader";
import { Skeleton, StateCard } from "@/components/ui/StateCard";
import { StatusPill } from "@/components/ui/StatusPill";
import { useTenant } from "@/features/tenant/TenantContext";
import { errorMessage } from "@/lib/api/problem";
import { formatRate } from "@/lib/rates";

import { listBranches, listRestaurants, type Branch, type Restaurant } from "../api";
import { AddBranchDialog } from "./AddBranchDialog";

/*
 * `/t/{tenantId}/branches` (FR-006, FR-012, FR-013, BR-004). Lists the branches the caller can
 * access (the server filters them); OWNER can add one. New, follows design/demo-ui `TableLibrary`
 * (`.data-table-lib`) on wide screens and card rows on phones.
 */

type Load =
  | { state: "loading" }
  | { state: "error"; message: string }
  | { state: "ready"; branches: Branch[]; restaurants: Restaurant[] };

export function BranchesPage() {
  const { tenantId, isOwner, membership, reportTenantError } = useTenant();
  const [load, setLoad] = useState<Load>({ state: "loading" });
  const [dialogOpen, setDialogOpen] = useState(false);
  const [dialogKey, setDialogKey] = useState(0);
  const [highlight, setHighlight] = useState<string | null>(null);

  const fetchAll = useCallback(
    () =>
      Promise.all([listBranches(tenantId), listRestaurants(tenantId)]).then(
        ([branches, restaurants]) => setLoad({ state: "ready", branches, restaurants }),
        (error: unknown) => {
          if (!reportTenantError(error)) setLoad({ state: "error", message: errorMessage(error) });
        },
      ),
    [tenantId, reportTenantError],
  );

  useEffect(() => {
    void fetchAll();
  }, [fetchAll]);

  const retry = () => {
    setLoad({ state: "loading" });
    void fetchAll();
  };

  const onCreated = (branch: Branch) => {
    setDialogOpen(false);
    setHighlight(branch.id);
    toast.success("Branch added", { description: `${branch.name} (${branch.code}) is ready.` });
    void fetchAll();
  };

  const restricted = membership.role !== "OWNER" && !membership.allBranches;
  const canAdd = isOwner && load.state === "ready";

  return (
    <>
      <PageHeader
        title="Branches"
        description={
          restricted
            ? "The branches you're assigned to."
            : "Every location in your business, with its code, tax and service charge."
        }
        actions={
          isOwner && (
            <Button
              icon="plus"
              onClick={() => {
                setDialogKey((k) => k + 1);
                setDialogOpen(true);
              }}
              disabled={!canAdd}
            >
              Add branch
            </Button>
          )
        }
      />

      {load.state === "loading" && <BranchesLoading />}

      {load.state === "error" && (
        <StateCard
          icon="alert"
          tone="error"
          title="Branches could not be loaded"
          actions={
            <Button variant="outline" icon="refresh" onClick={retry}>
              Try again
            </Button>
          }
        >
          {load.message} Your data has not been changed.
        </StateCard>
      )}

      {load.state === "ready" && load.branches.length === 0 && (
        <StateCard icon="store" title="No branches to show">
          {isOwner
            ? "Add a branch to start taking orders there."
            : "You aren't assigned to any branch yet. Ask the restaurant owner to assign you."}
        </StateCard>
      )}

      {load.state === "ready" && load.branches.length > 0 && (
        <BranchList branches={load.branches} restaurants={load.restaurants} highlight={highlight} />
      )}

      {load.state === "ready" && isOwner && (
        <AddBranchDialog
          key={dialogKey}
          open={dialogOpen}
          onClose={() => setDialogOpen(false)}
          onCreated={onCreated}
          onTenantError={reportTenantError}
          onRestaurantsStale={() => void fetchAll()}
          tenantId={tenantId}
          restaurants={load.restaurants}
        />
      )}
    </>
  );
}

function BranchList({
  branches,
  restaurants,
  highlight,
}: {
  branches: Branch[];
  restaurants: Restaurant[];
  highlight: string | null;
}) {
  const restaurantName = (id: string) => restaurants.find((r) => r.id === id)?.name ?? "—";
  const showRestaurant = restaurants.length > 1;
  const count = `${branches.length} ${branches.length === 1 ? "branch" : "branches"}`;

  return (
    <section aria-label="Branches" className="overflow-hidden rounded-[14px] border border-line bg-white shadow-card">
      {/* Phones and small tablets: one card per branch. */}
      <ul className="divide-y divide-[#edf2f7] md:hidden">
        {branches.map((b) => (
          <li key={b.id} className={b.id === highlight ? "bg-[#f8fbff]" : undefined}>
            <div className="flex flex-col gap-3 p-4">
              <div className="flex items-start justify-between gap-3">
                <div className="min-w-0">
                  <p className="truncate text-[15px] font-semibold text-ink">{b.name}</p>
                  <p className="mt-0.5 font-mono text-[13px] text-muted">{b.code}</p>
                </div>
                <BranchStatus status={b.status} />
              </div>
              <dl className="grid grid-cols-2 gap-x-4 gap-y-2 text-[13px]">
                {showRestaurant && <Detail label="Restaurant" value={restaurantName(b.restaurantId)} wide />}
                <Detail label="Service charge" value={formatRate(b.serviceChargeRate)} />
                <Detail label="Tax" value={formatRate(b.taxRate)} />
                {b.address && <Detail label="Address" value={b.address} wide />}
              </dl>
            </div>
          </li>
        ))}
      </ul>

      {/* Tablet and desktop: the data table. */}
      <table className="hidden w-full border-collapse text-left text-sm md:table">
        <caption className="sr-only">Branches you can access</caption>
        <thead className="bg-surface-2 text-xs font-bold uppercase tracking-[0.03em] text-muted">
          <tr>
            <th scope="col" className="h-10 px-4 font-bold">Branch</th>
            <th scope="col" className="h-10 px-4 font-bold">Code</th>
            {showRestaurant && <th scope="col" className="h-10 px-4 font-bold">Restaurant</th>}
            <th scope="col" className="hidden h-10 px-4 font-bold lg:table-cell">Address</th>
            <th scope="col" className="h-10 px-4 text-right font-bold">Service charge</th>
            <th scope="col" className="h-10 px-4 text-right font-bold">Tax</th>
            <th scope="col" className="h-10 px-4 font-bold">Status</th>
          </tr>
        </thead>
        <tbody>
          {branches.map((b) => (
            <tr
              key={b.id}
              className={`border-t border-[#edf2f7] transition-colors ${b.id === highlight ? "bg-[#f8fbff]" : "hover:bg-[#fbfcfe]"}`}
            >
              <th scope="row" className="h-14 max-w-[260px] px-4 font-semibold text-ink">
                <span className="block truncate">{b.name}</span>
              </th>
              <td className="px-4 font-mono text-[13px] text-[#334155]">{b.code}</td>
              {showRestaurant && <td className="px-4 text-[#334155]">{restaurantName(b.restaurantId)}</td>}
              <td className="hidden max-w-[280px] px-4 text-muted lg:table-cell">
                <span className="block truncate">{b.address ?? "—"}</span>
              </td>
              <td className="px-4 text-right tabular-nums text-[#334155]">{formatRate(b.serviceChargeRate)}</td>
              <td className="px-4 text-right tabular-nums text-[#334155]">{formatRate(b.taxRate)}</td>
              <td className="px-4">
                <BranchStatus status={b.status} />
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      <footer className="flex min-h-12 items-center border-t border-[#edf2f7] px-4 text-[13px] text-muted">{count}</footer>
    </section>
  );
}

function Detail({ label, value, wide = false }: { label: string; value: string; wide?: boolean }) {
  return (
    <div className={wide ? "col-span-2 min-w-0" : "min-w-0"}>
      <dt className="text-xs text-[#94a3b8]">{label}</dt>
      <dd className="truncate text-[#334155]">{value}</dd>
    </div>
  );
}

function BranchStatus({ status }: { status: Branch["status"] }) {
  return status === "ACTIVE" ? (
    <StatusPill tone="success" size="sm" dot>
      Active
    </StatusPill>
  ) : (
    <StatusPill tone="neutral" size="sm" dot>
      Inactive
    </StatusPill>
  );
}

function BranchesLoading() {
  return (
    <div role="status" aria-label="Loading branches" className="overflow-hidden rounded-[14px] border border-line bg-white">
      <div className="h-10 bg-surface-2" />
      {Array.from({ length: 3 }, (_, i) => (
        <div key={i} className="flex items-center gap-4 border-t border-[#edf2f7] px-4 py-4">
          <Skeleton className="h-4 w-1/4" />
          <Skeleton className="h-4 w-16" />
          <Skeleton className="ml-auto h-4 w-12" />
          <Skeleton className="h-6 w-16 rounded-full" />
        </div>
      ))}
    </div>
  );
}
