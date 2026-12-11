"use client";

import { useRef } from "react";

import Link from "next/link";
import { usePathname } from "next/navigation";

import { Icon } from "@/components/ui/Icon";
import { Logo } from "@/components/ui/Logo";
import { changePasswordHref } from "@/features/auth/landing";
import { roleLabels, type Me, type Membership } from "@/features/auth/types";
import { cn } from "@/lib/cn";
import { initials } from "@/lib/initials";
import { useActiveIndicator } from "@/lib/motion/useActiveIndicator";

import { navFor } from "../navigation";
import { TenantSwitcher } from "./TenantSwitcher";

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

      {/* Phones only: from 768px the header pill shows the tenant and switches it. */}
      <div className="border-b border-[#edf2f7] pb-3 md:hidden">
        <TenantSwitcher me={me} membership={membership} onNavigate={onNavigate} />
      </div>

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
        <span className="sf-rail-label flex shrink-0 items-center gap-0.5">
          {/* Account menu items from design/demo-ui `DropdownLibrary` ("Change password", "Sign out"). */}
          <Link
            href={changePasswordHref(pathname)}
            onClick={onNavigate}
            className="grid h-11 w-11 place-items-center rounded-[10px] text-muted transition-[background-color,color,transform] duration-[var(--sf-duration-press)] ease-sf-out hover:bg-brand-subtle hover:text-brand focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 active:scale-95"
            aria-label="Change password"
            title="Change password"
          >
            <Icon name="lock" size={18} />
          </Link>
          <button
            type="button"
            onClick={onLogout}
            className="grid h-11 w-11 place-items-center rounded-[10px] text-muted transition-[background-color,color,transform] duration-[var(--sf-duration-press)] ease-sf-out hover:bg-[#fef2f2] hover:text-error focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 active:scale-95"
            aria-label="Log out"
            title="Log out"
          >
            <Icon name="logout" size={18} />
          </button>
        </span>
      </footer>
    </div>
  );
}
