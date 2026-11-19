"use client";

import { useEffect, useId, useRef, useState } from "react";

import Link from "next/link";

import { Icon } from "@/components/ui/Icon";
import { membershipScope } from "@/features/auth/components/WorkspacePicker";
import { roleLabels, type Me, type Membership } from "@/features/auth/types";
import { cn } from "@/lib/cn";
import { initials } from "@/lib/initials";
import { usePresence } from "@/lib/motion/usePresence";

/**
 * Active tenant, and with several memberships a workspace switcher (FR-070). From design/demo-ui
 * `.dash-tenant`, restyled as one quiet surface:
 * - `pill` (header, from 768px): store icon, tenant name · scope.
 * - `box` (phone "More" drawer): initials badge, name, scope.
 */
export function TenantSwitcher({
  me,
  membership,
  onNavigate,
  variant = "box",
}: {
  me: Me;
  membership: Membership;
  onNavigate?: () => void;
  variant?: "box" | "pill";
}) {
  const [open, setOpen] = useState(false);
  const panel = usePresence(open, 170);
  const panelId = useId();
  const rootRef = useRef<HTMLDivElement>(null);
  const others = me.memberships.filter((m) => m.tenantId !== membership.tenantId);
  const canSwitch = others.length > 0;

  useEffect(() => {
    if (!open) return;
    const onPointer = (event: PointerEvent) => {
      if (!rootRef.current?.contains(event.target as Node)) setOpen(false);
    };
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") setOpen(false);
    };
    document.addEventListener("pointerdown", onPointer);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("pointerdown", onPointer);
      document.removeEventListener("keydown", onKey);
    };
  }, [open]);

  const pill = variant === "pill";
  const body = pill ? (
    <>
      <Icon name="store" size={15} className="shrink-0 text-muted" />
      <b className="truncate font-semibold text-ink">{membership.tenantName}</b>
      <span aria-hidden className="text-[#cbd5e1]">·</span>
      <span className="shrink-0 text-muted">{membershipScope(membership)}</span>
    </>
  ) : (
    <>
      <i className="grid h-9 w-9 shrink-0 place-items-center rounded-[10px] bg-white text-xs font-extrabold not-italic text-brand shadow-[0_1px_2px_rgba(15,23,42,0.06)]">
        {initials(membership.tenantName)}
      </i>
      <span className="flex min-w-0 flex-1 flex-col text-left leading-tight">
        <b className="truncate text-sm font-semibold text-ink">{membership.tenantName}</b>
        <small className="truncate text-xs text-muted">{membershipScope(membership)}</small>
      </span>
    </>
  );
  const box = pill
    ? "flex h-9 max-w-72 items-center gap-2 overflow-hidden rounded-full bg-surface-2 px-3 text-[13px]"
    : "flex min-h-12 w-full items-center gap-2.5 overflow-hidden rounded-xl bg-surface-2 p-1.5 pr-2.5";

  if (!canSwitch) return <div className={box}>{body}</div>;

  return (
    <div ref={rootRef} className="relative">
      <button
        type="button"
        aria-expanded={open}
        aria-controls={panelId}
        onClick={() => setOpen((o) => !o)}
        className={cn(
          box,
          "transition-[background-color,transform] duration-[var(--sf-duration-press)] ease-sf-out hover:bg-brand-subtle focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 active:scale-[0.98]",
        )}
      >
        {body}
        <span className="sr-only">Switch tenant</span>
        <Icon
          name="chevronDown"
          size={16}
          className={cn("shrink-0 text-[#94a3b8] transition-transform duration-200", open && "rotate-180")}
        />
      </button>
      {panel.mounted && (
        <div
          id={panelId}
          data-state={panel.state}
          className={cn(
            // Scales from the trigger above it (origin-top), never from 0; opacity + transform only.
            pill ? "right-0 w-72 origin-top-right" : "inset-x-0 origin-top",
            "absolute top-full z-30 mt-2 rounded-xl border border-line bg-white p-1.5 shadow-[0_16px_40px_rgba(15,23,42,0.14)]",
            "transition-[opacity,transform] duration-[var(--sf-duration-popover)] ease-sf-out",
            "starting:-translate-y-1 starting:scale-[0.97] starting:opacity-0",
            "data-[state=closed]:pointer-events-none data-[state=closed]:-translate-y-1 data-[state=closed]:scale-[0.97] data-[state=closed]:opacity-0",
          )}
        >
          <p className="px-2.5 pb-1 pt-1.5 text-[11px] font-extrabold uppercase tracking-[0.07em] text-[#94a3b8]">
            Switch workspace
          </p>
          <ul>
            {me.memberships.map((m) => {
              const current = m.tenantId === membership.tenantId;
              return (
                <li key={m.tenantId}>
                  <Link
                    href={`/t/${m.tenantId}`}
                    aria-current={current ? "page" : undefined}
                    onClick={() => {
                      setOpen(false);
                      onNavigate?.();
                    }}
                    className={cn(
                      "flex min-h-11 items-center gap-2.5 rounded-[10px] px-2.5 py-2 text-left focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30",
                      current ? "bg-brand-subtle" : "hover:bg-surface-2",
                    )}
                  >
                    <i className="grid h-8 w-8 shrink-0 place-items-center rounded-lg bg-brand-soft text-[11px] font-extrabold not-italic text-brand">
                      {initials(m.tenantName)}
                    </i>
                    <span className="flex min-w-0 flex-1 flex-col">
                      <b className="truncate text-sm font-semibold text-ink">{m.tenantName}</b>
                      <small className="text-xs text-muted">
                        {roleLabels[m.role]} · {m.tenantStatus === "SUSPENDED" ? "Suspended" : membershipScope(m)}
                      </small>
                    </span>
                    {current && <Icon name="check" size={16} className="text-brand" />}
                  </Link>
                </li>
              );
            })}
          </ul>
        </div>
      )}
    </div>
  );
}
