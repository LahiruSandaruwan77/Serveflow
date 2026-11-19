"use client";

import { useEffect, useId, useRef, useState } from "react";

import { Icon } from "@/components/ui/Icon";
import { cn } from "@/lib/cn";
import { usePresence } from "@/lib/motion/usePresence";

/**
 * Header bell and its panel, ported from design/demo-ui `DashboardHeader` (`.header-icon`) and
 * `DashboardNotifications` (`.notification-popover`). Live order notifications arrive with real
 * time in M5 (FR-053, NFR-010); until then the panel shows its empty state and the bell has no
 * unread badge. Pass `unread` once events exist.
 */
export function NotificationsButton({ unread = 0 }: { unread?: number }) {
  const [open, setOpen] = useState(false);
  const panel = usePresence(open, 170);
  const panelId = useId();
  const rootRef = useRef<HTMLDivElement>(null);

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

  return (
    <div ref={rootRef} className="relative">
      <button
        type="button"
        aria-expanded={open}
        aria-controls={panelId}
        aria-label={unread > 0 ? `Notifications, ${unread} unread` : "Notifications"}
        onClick={() => setOpen((o) => !o)}
        className={cn(
          "relative grid h-10 w-10 place-items-center rounded-[10px] border border-line bg-white text-[#475569]",
          "transition-[background-color,color,transform] duration-[var(--sf-duration-press)] ease-sf-out hover:bg-surface-2 hover:text-ink active:scale-95",
          "focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30",
          open && "bg-surface-2 text-ink",
        )}
      >
        <Icon name="bell" size={18} />
        {unread > 0 && (
          <i className="absolute -right-1.5 -top-1.5 grid h-5 min-w-5 place-items-center rounded-full border-2 border-white bg-error px-1 text-[10px] font-bold not-italic leading-none text-white">
            {unread > 9 ? "9+" : unread}
          </i>
        )}
      </button>

      {panel.mounted && (
        <div
          id={panelId}
          role="dialog"
          aria-label="Notifications"
          data-state={panel.state}
          className={cn(
            "absolute right-0 top-full z-30 mt-2 w-[min(22rem,calc(100vw-2rem))] origin-top-right rounded-2xl border border-line bg-white p-3 shadow-[0_15px_32px_rgba(15,23,42,0.1)]",
            "transition-[opacity,transform] duration-[var(--sf-duration-popover)] ease-sf-out",
            "starting:-translate-y-1 starting:scale-[0.97] starting:opacity-0",
            "data-[state=closed]:pointer-events-none data-[state=closed]:-translate-y-1 data-[state=closed]:scale-[0.97] data-[state=closed]:opacity-0",
          )}
        >
          <header className="flex min-h-10 items-center px-2">
            <b className="text-[15px] font-bold text-ink">Notifications</b>
          </header>
          <div className="flex flex-col items-center gap-2 border-t border-[#edf2f7] px-4 pb-4 pt-6 text-center">
            <span className="grid h-11 w-11 place-items-center rounded-xl bg-brand-subtle text-brand">
              <Icon name="bell" size={20} />
            </span>
            <b className="text-sm font-semibold text-ink">You&apos;re all caught up</b>
            <p className="text-[13px] text-muted">New orders and updates will show here.</p>
          </div>
        </div>
      )}
    </div>
  );
}
