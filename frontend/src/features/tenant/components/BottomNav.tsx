"use client";

import type { ReactNode, Ref } from "react";

import Link from "next/link";
import { usePathname } from "next/navigation";

import { Icon, type IconName } from "@/components/ui/Icon";
import type { TenantRole } from "@/features/auth/types";
import { cn } from "@/lib/cn";

import { bottomNavFor } from "../navigation";

/**
 * Bottom navigation for phones and tablets (in the phone/tablet shell), where the thumb rests. Up to four pages
 * from `bottomNavFor`, then "More", which opens the drawer from the right. New, follows the Demo UI
 * sidebar link states (brand-subtle highlight, brand text) and `--sf-*` tokens.
 *
 * - Phones: icon in a pill with the label under it.
 * - Tablets (from 640px): icon and label side by side in one pill, centered in a narrower bar.
 */
export function BottomNav({
  tenantId,
  role,
  moreOpen,
  onMore,
  moreButtonRef,
}: {
  tenantId: string;
  role: TenantRole;
  moreOpen: boolean;
  onMore: () => void;
  moreButtonRef: Ref<HTMLButtonElement>;
}) {
  const pathname = usePathname();
  const base = `/t/${tenantId}`;

  return (
    <nav
      aria-label="Primary"
      className={cn(
        "fixed inset-x-0 bottom-0 z-20 bg-white pb-[env(safe-area-inset-bottom)] desk:hidden",
        // Mirror of the header curve: the canvas meets the white bar with rounded corners. A white
        // strip sits above the bar and a canvas-coloured strip with rounded bottom corners over it.
        "before:pointer-events-none before:absolute before:inset-x-0 before:bottom-full before:h-[var(--sf-dashboard-canvas-radius)] before:bg-white",
        "after:pointer-events-none after:absolute after:inset-x-0 after:bottom-full after:h-[var(--sf-dashboard-canvas-radius)] after:rounded-b-[var(--sf-dashboard-canvas-radius)] after:bg-canvas",
      )}
    >
      <ul className="mx-auto flex h-16 max-w-2xl items-stretch px-1 sm:gap-2 sm:px-4">
        {bottomNavFor(role).map((item) => {
          const href = `${base}${item.path}`;
          const active = item.path === "" ? pathname === base : pathname.startsWith(href);
          return (
            <li key={item.label} className="flex flex-1">
              <Link href={href} aria-current={active ? "page" : undefined} className={slotClasses}>
                <Slot icon={item.icon} label={item.short ?? item.label} active={active} />
              </Link>
            </li>
          );
        })}
        <li className="flex flex-1">
          <button
            ref={moreButtonRef}
            type="button"
            onClick={onMore}
            aria-expanded={moreOpen}
            aria-controls="sf-sidebar"
            className={slotClasses}
          >
            <Slot icon="more" label="More" active={moreOpen} />
          </button>
        </li>
      </ul>
    </nav>
  );
}

const slotClasses = cn(
  "group flex flex-1 select-none flex-col items-center justify-center gap-1 rounded-xl sm:flex-row",
  "focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-inset focus-visible:ring-brand-accent/30",
);

function Slot({ icon, label, active }: { icon: IconName; label: ReactNode; active: boolean }) {
  return (
    <>
      <span
        className={cn(
          "flex h-8 w-14 items-center justify-center gap-2 rounded-full sm:h-10 sm:w-auto sm:px-4",
          "transition-[background-color,color,transform] duration-[var(--sf-duration-press)] ease-sf-out group-active:scale-95",
          active ? "bg-brand-subtle text-brand" : "text-muted",
        )}
      >
        <Icon name={icon} size={21} />
        <span className="hidden text-sm font-semibold sm:inline">{label}</span>
      </span>
      <span className={cn("text-[11px] font-semibold leading-none sm:hidden", active ? "text-brand" : "text-muted")}>
        {label}
      </span>
    </>
  );
}
