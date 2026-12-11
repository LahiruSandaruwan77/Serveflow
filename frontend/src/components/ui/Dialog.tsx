"use client";

import { useEffect, useId, useRef, type PointerEvent as ReactPointerEvent, type ReactNode } from "react";

import { usePresence } from "@/lib/motion/usePresence";

import { cn } from "@/lib/cn";

import { Icon, type IconName } from "./Icon";

/**
 * Form modal ported from design/demo-ui `DialogLibrary` (`.dialog-demo.standard`): eyebrow,
 * title, close button, body, right-aligned footer. Built on the native <dialog> element for focus
 * trapping, Escape and the inert background.
 *
 * - From 640px: centered modal that fades and scales in and out (`.sf-dialog` in globals.css).
 * - Phones: bottom sheet (`.bottom-sheet-demo`) with a grab handle. It slides up, and can be
 *   dragged down to dismiss; the drag moves it with `transform` only, outside React state.
 * - `icon` adds the tinted tile of the confirmation dialogs (`.dialog-demo.confirm`,
 *   `.dialog-demo.destructive`).
 */
const iconTones = {
  brand: "bg-brand-subtle text-brand",
  destructive: "bg-[#fee2e2] text-error",
} as const;

const EXIT_MS = 320;
const DISMISS_DISTANCE = 96;
const DISMISS_VELOCITY = 0.5; // px per ms

export function Dialog({
  open,
  onClose,
  eyebrow,
  title,
  children,
  footer,
  busy = false,
  icon,
  iconTone = "brand",
}: {
  open: boolean;
  onClose: () => void;
  eyebrow?: string;
  title: string;
  children: ReactNode;
  footer?: ReactNode;
  /** While true, Escape, the backdrop, dragging and the close button do nothing (request in flight). */
  busy?: boolean;
  icon?: IconName;
  iconTone?: keyof typeof iconTones;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  // Unique per dialog, so a confirmation opened over another dialog is labelled by its own title.
  const titleId = useId();
  const { mounted, state } = usePresence(open, EXIT_MS);
  const drag = useRef<{ y: number; t: number; dy: number; id: number } | null>(null);

  // showModal() on open; close() only after the exit animation has played.
  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (mounted && !dialog.open) {
      dialog.style.transform = "";
      dialog.style.transition = "";
      dialog.showModal();
    }
    if (!mounted && dialog.open) dialog.close();
  }, [mounted]);

  const requestClose = () => {
    if (!busy) onClose();
  };

  const onPointerDown = (event: ReactPointerEvent<HTMLElement>) => {
    if (busy || event.pointerType === "mouse" || window.matchMedia("(min-width: 640px)").matches) return;
    if ((event.target as HTMLElement).closest("button")) return;
    drag.current = { y: event.clientY, t: event.timeStamp, dy: 0, id: event.pointerId };
    event.currentTarget.setPointerCapture(event.pointerId);
  };

  const onPointerMove = (event: ReactPointerEvent<HTMLElement>) => {
    const d = drag.current;
    const dialog = ref.current;
    if (!d || !dialog || event.pointerId !== d.id) return;
    // Follow the finger downwards; resist upwards so the sheet never detaches from the bottom.
    const raw = event.clientY - d.y;
    d.dy = raw > 0 ? raw : raw / 6;
    dialog.style.transition = "none";
    dialog.style.transform = `translate3d(0, ${d.dy}px, 0)`;
  };

  const onPointerUp = (event: ReactPointerEvent<HTMLElement>) => {
    const d = drag.current;
    const dialog = ref.current;
    drag.current = null;
    if (!d || !dialog) return;
    const velocity = d.dy / Math.max(1, event.timeStamp - d.t);
    dialog.style.transition = "";
    if (d.dy > DISMISS_DISTANCE || velocity > DISMISS_VELOCITY) {
      // Continue from where the finger let go to fully off-screen, then close.
      dialog.style.transform = "translate3d(0, 100%, 0)";
      onClose();
    } else {
      dialog.style.transform = "";
    }
  };

  if (!mounted) return null;

  return (
    <dialog
      ref={ref}
      data-state={state}
      aria-labelledby={titleId}
      onCancel={(event) => {
        event.preventDefault();
        requestClose();
      }}
      onClick={(event) => {
        // A click on the backdrop lands on the <dialog> element itself.
        if (event.target === ref.current) requestClose();
      }}
      className={
        "sf-dialog m-0 mt-auto max-h-[92dvh] w-full max-w-none overflow-hidden rounded-t-[24px] border-0 bg-white p-0 text-ink shadow-[0_-12px_40px_rgba(15,23,42,0.18)] " +
        "sm:m-auto sm:max-h-[88dvh] sm:w-[min(640px,calc(100vw-48px))] sm:rounded-card sm:border sm:border-line sm:shadow-[0_16px_32px_rgba(15,23,42,0.18)]"
      }
    >
      <div className="flex max-h-[inherit] flex-col">
        <header
          onPointerDown={onPointerDown}
          onPointerMove={onPointerMove}
          onPointerUp={onPointerUp}
          onPointerCancel={onPointerUp}
          className="touch-none select-none px-5 pb-2 pt-2.5 sm:touch-auto sm:select-auto sm:px-6 sm:pt-6"
        >
          {/* Grab handle (phones only). */}
          <span aria-hidden className="mx-auto mb-3 block h-1.5 w-10 rounded-full bg-[#cbd5e1] sm:hidden" />
          <div className="flex items-start justify-between gap-4">
            <span className="flex flex-col">
              {icon && (
                <i className={cn("mb-3 grid h-11 w-11 place-items-center rounded-xl", iconTones[iconTone])}>
                  <Icon name={icon} size={20} />
                </i>
              )}
              {eyebrow && (
                <small className="text-[11px] font-extrabold uppercase tracking-[0.06em] text-[#94a3b8]">{eyebrow}</small>
              )}
              <h2 id={titleId} className="mt-1 text-lg font-bold tracking-[-0.015em]">
                {title}
              </h2>
            </span>
            <button
              type="button"
              onClick={requestClose}
              disabled={busy}
              aria-label="Close"
              // Phones close the sheet with the grab handle, the backdrop or Cancel; the X shows from 640px.
              className="-mr-2 hidden h-11 w-11 place-items-center sm:grid rounded-[10px] text-muted transition-transform duration-[var(--sf-duration-press)] ease-sf-out hover:bg-surface-2 focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 active:scale-95 disabled:opacity-50"
            >
              <Icon name="close" size={18} />
            </button>
          </div>
        </header>
        <div className="overflow-y-auto overscroll-contain px-5 py-4 sm:px-6">{children}</div>
        {footer && (
          <footer className="flex flex-col-reverse gap-2 border-t border-line px-5 pb-[max(1rem,env(safe-area-inset-bottom))] pt-4 sm:flex-row sm:justify-end sm:px-6 sm:pb-4 [&>button]:w-full sm:[&>button]:w-auto">
            {footer}
          </footer>
        )}
      </div>
    </dialog>
  );
}
