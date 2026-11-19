"use client";

import { useEffect, useId, useRef, useState } from "react";

import Link from "next/link";
import { usePathname } from "next/navigation";

import { Icon } from "@/components/ui/Icon";
import { Logo } from "@/components/ui/Logo";
import { membershipScope } from "@/features/auth/components/WorkspacePicker";
import { roleLabels, type Me, type Membership } from "@/features/auth/types";
import { cn } from "@/lib/cn";
import { initials } from "@/lib/initials";
import { useActiveIndicator } from "@/lib/motion/useActiveIndicator";
import { usePresence } from "@/lib/motion/usePresence";

import { navFor } from "../navigation";

/**
 * Dashboard sidebar ported from design/demo-ui `DashboardSidebar` (`.dashboard-sidebar`):
 * logo, active-tenant switcher (`.dash-tenant`), grouped navigation and the user footer.
 */
export function Sidebar({
  tenantId,
  membership,
  me,
  hideOnMobile = [],
  onNavigate,
  onLogout,
}: {
  tenantId: string;
  membership: Membership;
  me: Me;
  /** Labels already in the bottom bar: left out of the "More" drawer in the phone/tablet shell. */
  hideOnMobile?: string[];
  onNavigate?: () => void;
  onLogout: () => void;
}) {
  const pathname = usePathname();
  const base = `/t/${tenantId}`;
  const groups = navFor(membership.role);
  const navRef = useRef<HTMLElement>(null);
  // One highlight that slides to the active page instead of each link switching on/off.
  const { indicatorRef, moveTo } = useActiveIndicator<HTMLElement, HTMLSpanElement>(navRef, 'a[aria-current="page"]', [
    pathname,
    hideOnMobile.join(),
  ]);

  return (
    <div className="flex h-full flex-col bg-white px-4 pb-[max(1rem,env(safe-area-inset-bottom))] pt-[calc(env(safe-area-inset-top)+1.25rem)]">
      <Link
        href={base}
        onClick={onNavigate}
        className="sf-rail-logo mb-5 self-start rounded-lg px-2 focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30"
        aria-label="Serveflow dashboard"
      >
        <Logo className="origin-left scale-[0.86]" />
      </Link>

      <TenantSwitcher me={me} membership={membership} onNavigate={onNavigate} />

      {/*
        Phones and tablets ("More" drawer): only working pages that are not already in the bottom
        bar, no group headings. Desktop keeps the full Demo UI navigation with "Soon" items.
      */}
      <nav ref={navRef} aria-label="Main" className="relative -mx-1 mt-5 flex flex-1 flex-col gap-1 overflow-y-auto overflow-x-hidden overscroll-contain px-1 touch-pan-y [scrollbar-width:none] [&::-webkit-scrollbar]:hidden pb-4 desk:gap-5">
        <span
          ref={indicatorRef}
          aria-hidden
          className="pointer-events-none absolute left-1 right-1 top-0 rounded-[10px] bg-sf-gradient opacity-0 shadow-[0_6px_12px_rgba(37,99,235,0.17)] transition-[transform,height] duration-[var(--sf-duration-rail)] ease-sf-drawer"
        />
        {groups.map((group) => (
          <div
            key={group.label}
            className={cn("flex flex-col gap-1 desk:gap-0.5", group.items.every((i) => i.path === undefined || hideOnMobile.includes(i.label)) && "compact:hidden")}
          >
            <p className="sf-rail-label truncate px-3 pb-1.5 text-[11px] font-extrabold uppercase tracking-[0.07em] text-[#94a3b8] compact:hidden">
              {group.label}
            </p>
            <ul className="flex flex-col gap-0.5">
              {group.items.map((item) => {
                if (item.path === undefined) {
                  return (
                    <li key={item.label} className="compact:hidden">
                      <span
                        aria-disabled="true"
                        className="flex min-h-10 cursor-default items-center gap-3 overflow-hidden rounded-[10px] px-3 text-sm text-[#94a3b8] pointer-coarse:min-h-11 desk:px-[15px]"
                      >
                        <Icon name={item.icon} size={17} className="shrink-0" />
                        <span className="sf-rail-label flex-1 truncate">{item.label}</span>
                        <em className="sf-rail-label rounded-full bg-surface-2 px-2 py-0.5 text-[10px] font-bold not-italic uppercase tracking-wide text-[#94a3b8]">
                          Soon
                        </em>
                      </span>
                    </li>
                  );
                }
                const href = `${base}${item.path}`;
                const active = item.path === "" ? pathname === base : pathname.startsWith(href);
                return (
                  <li key={item.label} className={hideOnMobile.includes(item.label) ? "compact:hidden" : undefined}>
                    <Link
                      href={href}
                      onClick={(event) => {
                        moveTo(event.currentTarget);
                        onNavigate?.();
                      }}
                      aria-current={active ? "page" : undefined}
                      className={cn(
                        "relative flex min-h-10 items-center gap-3 overflow-hidden rounded-[10px] px-3 text-sm font-medium pointer-coarse:min-h-11 desk:px-[15px]",
                        // Text colour crossfades in step with the sliding highlight (same duration).
                        "[transition:color_var(--sf-duration-rail)_var(--sf-ease-drawer),background-color_var(--sf-duration-press)_var(--sf-ease-out),transform_var(--sf-duration-press)_var(--sf-ease-out)] active:scale-[0.98]",
                        "focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30",
                        active
                          ? "text-white"
                          : "text-muted hover:bg-brand-subtle hover:text-brand",
                      )}
                    >
                      <Icon name={item.icon} size={17} className="shrink-0" />
                      <span className="sf-rail-label flex-1 truncate">{item.label}</span>
                    </Link>
                  </li>
                );
              })}
            </ul>
          </div>
        ))}
      </nav>

      <footer className="flex items-center gap-3 overflow-hidden border-t border-line px-1 pt-4">
        <i className="grid h-10 w-10 shrink-0 place-items-center rounded-full bg-brand-soft text-[13px] font-extrabold not-italic text-brand">
          {initials(me.fullName)}
        </i>
        <span className="sf-rail-label flex min-w-0 flex-1 flex-col">
          <b className="truncate text-sm font-semibold text-ink">{me.fullName}</b>
          <small className="text-xs uppercase tracking-wide text-[#94a3b8]">{roleLabels[membership.role]}</small>
        </span>
        <button
          type="button"
          onClick={onLogout}
          className="sf-rail-label grid h-11 w-11 place-items-center rounded-[10px] text-muted transition-[background-color,color,transform] duration-[var(--sf-duration-press)] ease-sf-out hover:bg-[#fef2f2] hover:text-error focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 active:scale-95"
          aria-label="Log out"
          title="Log out"
        >
          <Icon name="logout" size={18} />
        </button>
      </footer>
    </div>
  );
}

/** `.dash-tenant`: shows the active tenant; with several memberships it opens a switcher (FR-070). */
function TenantSwitcher({
  me,
  membership,
  onNavigate,
}: {
  me: Me;
  membership: Membership;
  onNavigate?: () => void;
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

  const body = (
    <>
      <i className="grid h-9 w-9 shrink-0 place-items-center rounded-[10px] bg-white text-xs font-extrabold not-italic text-brand shadow-[0_1px_2px_rgba(15,23,42,0.06)]">
        {initials(membership.tenantName)}
      </i>
      <span className="sf-rail-label flex min-w-0 flex-1 flex-col text-left leading-tight">
        <b className="truncate text-sm font-semibold text-ink">{membership.tenantName}</b>
        <small className="truncate text-xs text-muted">{membershipScope(membership)}</small>
      </span>
    </>
  );
  // Same quiet surface as the header's tenant pill: soft fill, no border, no label.
  const box = "flex min-h-12 w-full items-center gap-2.5 overflow-hidden rounded-xl bg-surface-2 p-1.5 pr-2.5";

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
          className={cn("sf-rail-label shrink-0 text-[#94a3b8] transition-transform duration-200", open && "rotate-180")}
        />
      </button>
      {panel.mounted && (
        <div
          id={panelId}
          data-state={panel.state}
          className={cn(
            // Scales from the trigger above it (origin-top), never from 0; opacity + transform only.
            "absolute inset-x-0 top-full z-30 mt-2 origin-top rounded-xl border border-line bg-white p-1.5 shadow-[0_16px_40px_rgba(15,23,42,0.14)]",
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
