"use client";

import { useCallback, useEffect, useState } from "react";

import { toast } from "sonner";

import { Button } from "@/components/ui/Button";
import { Fab } from "@/components/ui/Fab";
import { PageHeader } from "@/components/ui/PageHeader";
import { StateCard } from "@/components/ui/StateCard";
import { StatusPill } from "@/components/ui/StatusPill";
import { listBranches, listRestaurants, type Branch, type Restaurant } from "@/features/branches/api";
import { useTenant } from "@/features/tenant/TenantContext";
import { errorMessage } from "@/lib/api/problem";
import { cn } from "@/lib/cn";

import { RestaurantDialog } from "./RestaurantDialog";
import { RestaurantsSkeleton } from "./RestaurantsSkeleton";

/*
 * `/t/{tenantId}/restaurants` (FR-011, ADR-12). OWNER only. New, follows design/demo-ui
 * `TableLibrary` ("Restaurants table": Restaurant · Branches · Status) on wide screens and the
 * grouped card rows of the branches page on phones.
 */

type Load =
  | { state: "loading" }
  | { state: "error"; message: string }
  | { state: "ready"; restaurants: Restaurant[]; branches: Branch[] };

type Editor = { open: boolean; key: number; restaurant?: Restaurant };

export function RestaurantsPage() {
  const { tenantId, isOwner, reportTenantError } = useTenant();
  const [load, setLoad] = useState<Load>({ state: "loading" });
  const [editor, setEditor] = useState<Editor>({ open: false, key: 0 });
  const [highlight, setHighlight] = useState<string | null>(null);

  const fetchAll = useCallback(
    () =>
      Promise.all([listRestaurants(tenantId), listBranches(tenantId)]).then(
        ([restaurants, branches]) => setLoad({ state: "ready", restaurants, branches }),
        (error: unknown) => {
          if (!reportTenantError(error)) setLoad({ state: "error", message: errorMessage(error) });
        },
      ),
    [tenantId, reportTenantError],
  );

  useEffect(() => {
    if (isOwner) void fetchAll();
  }, [fetchAll, isOwner]);

  if (!isOwner) {
    return (
      <>
        <PageHeader title="Restaurants" />
        <StateCard icon="lock" tone="warning" title="Only the owner can manage restaurants">
          Ask the restaurant owner if a restaurant needs to be added or changed.
        </StateCard>
      </>
    );
  }

  const ready = load.state === "ready";
  const openEditor = (restaurant?: Restaurant) =>
    setEditor((e) => ({ open: true, key: e.key + 1, restaurant }));

  const branchesOf = (id: string) => (ready ? load.branches.filter((b) => b.restaurantId === id) : []);

  const onSaved = (restaurant: Restaurant, created: boolean) => {
    setEditor((e) => ({ ...e, open: false }));
    setHighlight(restaurant.id);
    toast.success(created ? "Restaurant added" : "Restaurant saved", { description: restaurant.name });
    void fetchAll();
  };

  return (
    <>
      <PageHeader
        title="Restaurants"
        actions={
          <Button icon="plus" onClick={() => openEditor()} disabled={!ready} className="compact:hidden">
            Add restaurant
          </Button>
        }
      />

      {ready && (
        <Fab icon="plus" onClick={() => openEditor()}>
          Add restaurant
        </Fab>
      )}

      {load.state === "loading" && <RestaurantsSkeleton />}

      {load.state === "error" && (
        <StateCard
          icon="alert"
          tone="error"
          title="Restaurants could not be loaded"
          actions={
            <Button
              variant="outline"
              icon="refresh"
              onClick={() => {
                setLoad({ state: "loading" });
                void fetchAll();
              }}
            >
              Try again
            </Button>
          }
        >
          {load.message} Your data has not been changed.
        </StateCard>
      )}

      {ready && load.restaurants.length === 0 && (
        <StateCard icon="store" title="No restaurants yet">
          Add a restaurant to group its branches and menu.
        </StateCard>
      )}

      {ready && load.restaurants.length > 0 && (
        <section
          aria-label="Restaurants"
          className="compact:mb-24 overflow-hidden rounded-[14px] border border-line bg-white shadow-card"
        >
          {/* Phones and small tablets: name and status, description, branch count, edit. */}
          <ul className="divide-y divide-[#edf2f7] md:hidden">
            {load.restaurants.map((r) => {
              const branches = branchesOf(r.id);
              return (
                <li key={r.id} className={cn("px-4 py-5", r.id === highlight && "bg-[#f8fbff]")}>
                  <div className="flex items-center justify-between gap-3">
                    <p className="min-w-0 truncate text-[17px] font-semibold tracking-[-0.01em] text-ink">{r.name}</p>
                    <RestaurantStatus status={r.status} />
                  </div>
                  {r.description && <p className="mt-1 line-clamp-2 text-sm text-muted">{r.description}</p>}
                  <div className="mt-4 flex items-end justify-between gap-3">
                    <div>
                      <p className="text-[11px] font-bold uppercase tracking-[0.05em] text-[#94a3b8]">Branches</p>
                      <p className="mt-0.5 text-[22px] font-bold leading-tight tabular-nums tracking-[-0.02em] text-ink">
                        {branches.length}
                      </p>
                    </div>
                    <Button variant="outline" size="sm" onClick={() => openEditor(r)} aria-label={`Edit ${r.name}`}>
                      Edit
                    </Button>
                  </div>
                </li>
              );
            })}
          </ul>

          {/* Tablet and desktop: the data table. */}
          <table className="hidden w-full border-collapse text-left text-sm md:table">
            <caption className="sr-only">Restaurants</caption>
            <thead className="bg-surface-2 text-xs font-bold uppercase tracking-[0.03em] text-muted">
              <tr>
                <th scope="col" className="h-10 px-4 font-bold">Restaurant</th>
                <th scope="col" className="h-10 px-4 text-right font-bold">Branches</th>
                <th scope="col" className="h-10 px-4 font-bold">Status</th>
                <th scope="col" className="h-10 w-px px-4">
                  <span className="sr-only">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {load.restaurants.map((r) => {
                const branches = branchesOf(r.id);
                const active = branches.filter((b) => b.status === "ACTIVE").length;
                return (
                  <tr
                    key={r.id}
                    className={cn(
                      "border-t border-[#edf2f7] transition-colors",
                      r.id === highlight ? "bg-[#f8fbff]" : "hover:bg-[#fbfcfe]",
                    )}
                  >
                    <th scope="row" className="max-w-[420px] px-4 py-3 font-normal">
                      <span className="block truncate font-semibold text-ink">{r.name}</span>
                      {r.description && <span className="block truncate text-[13px] text-muted">{r.description}</span>}
                    </th>
                    <td className="px-4 text-right tabular-nums text-[#334155]">
                      {branches.length}
                      {branches.length > 0 && active !== branches.length && (
                        <span className="text-muted"> ({active} active)</span>
                      )}
                    </td>
                    <td className="px-4">
                      <RestaurantStatus status={r.status} />
                    </td>
                    <td className="px-4 text-right">
                      <Button variant="ghost" size="sm" onClick={() => openEditor(r)} aria-label={`Edit ${r.name}`}>
                        Edit
                      </Button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </section>
      )}

      {ready && (
        <RestaurantDialog
          key={editor.key}
          open={editor.open}
          restaurant={editor.restaurant}
          activeBranches={
            editor.restaurant ? branchesOf(editor.restaurant.id).filter((b) => b.status === "ACTIVE").length : 0
          }
          tenantId={tenantId}
          onClose={() => setEditor((e) => ({ ...e, open: false }))}
          onSaved={onSaved}
          onTenantError={reportTenantError}
          onStale={() => void fetchAll()}
        />
      )}
    </>
  );
}

function RestaurantStatus({ status }: { status: Restaurant["status"] }) {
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
