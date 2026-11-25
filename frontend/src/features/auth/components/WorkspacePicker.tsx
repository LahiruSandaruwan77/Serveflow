"use client";

import Link from "next/link";

import { Icon } from "@/components/ui/Icon";
import { StatusPill } from "@/components/ui/StatusPill";
import { cn } from "@/lib/cn";
import { initials } from "@/lib/initials";

import { roleLabels, type Membership } from "../types";

export function membershipScope(m: Membership): string {
  if (m.role === "OWNER" || m.allBranches) return "All branches";
  const n = m.branchIds.length;
  return n === 1 ? "1 branch" : `${n} branches`;
}

/**
 * Tenant list ported from design/demo-ui AUTH-06 "Choose a workspace" (`.tenants`). Used after
 * login for users with several memberships and in the dashboard tenant switcher (FR-070).
 */
export function WorkspaceList({
  memberships,
  currentTenantId,
  onChoose,
  className,
}: {
  memberships: Membership[];
  currentTenantId?: string;
  onChoose?: () => void;
  className?: string;
}) {
  return (
    <ul className={cn("flex flex-col gap-2.5", className)}>
      {memberships.map((m) => {
        const current = m.tenantId === currentTenantId;
        return (
          <li key={m.tenantId}>
            <Link
              href={`/t/${m.tenantId}`}
              onClick={onChoose}
              aria-current={current ? "page" : undefined}
              className={
                "group flex min-h-16 w-full items-center gap-3 rounded-xl border p-3 text-left transition-colors duration-150 " +
                "focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 " +
                (current
                  ? "border-[#60a5fa] bg-brand-subtle"
                  : "border-line bg-white hover:border-[#93c5fd] hover:bg-brand-subtle")
              }
            >
              <i className="grid h-11 w-11 shrink-0 place-items-center rounded-[10px] bg-brand-soft text-[13px] font-extrabold not-italic text-brand-hover">
                {initials(m.tenantName)}
              </i>
              <span className="flex min-w-0 flex-1 flex-col">
                <b className="truncate text-[15px] font-semibold text-ink">{m.tenantName}</b>
                <small className="mt-0.5 text-[13px] text-muted">
                  {roleLabels[m.role]} · {membershipScope(m)}
                </small>
              </span>
              {m.tenantStatus === "SUSPENDED" && (
                <StatusPill tone="warning" size="sm">
                  Suspended
                </StatusPill>
              )}
              <Icon
                name={current ? "check" : "arrow"}
                className="text-muted transition-transform duration-150 group-hover:translate-x-0.5 group-hover:text-brand"
              />
            </Link>
          </li>
        );
      })}
    </ul>
  );
}
