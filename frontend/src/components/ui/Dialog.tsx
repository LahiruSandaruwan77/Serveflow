"use client";

import { useEffect, useRef, type ReactNode } from "react";

import { Icon } from "./Icon";

/**
 * Form modal ported from design/demo-ui `DialogLibrary` (`.dialog-demo.standard`): eyebrow,
 * title, close button, body, right-aligned footer. Built on the native <dialog> element for focus
 * trapping, Escape and the inert background. On phones it opens as a bottom sheet
 * (`.bottom-sheet-demo`).
 */
export function Dialog({
  open,
  onClose,
  eyebrow,
  title,
  children,
  footer,
  busy = false,
}: {
  open: boolean;
  onClose: () => void;
  eyebrow?: string;
  title: string;
  children: ReactNode;
  footer?: ReactNode;
  /** While true, Escape and the close button do nothing (a request is in flight). */
  busy?: boolean;
}) {
  const ref = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (open && !dialog.open) dialog.showModal();
    if (!open && dialog.open) dialog.close();
  }, [open]);

  return (
    <dialog
      ref={ref}
      aria-labelledby="sf-dialog-title"
      onCancel={(event) => {
        event.preventDefault();
        if (!busy) onClose();
      }}
      onClick={(event) => {
        // A click on the backdrop lands on the <dialog> element itself.
        if (event.target === ref.current && !busy) onClose();
      }}
      className={
        "m-0 mt-auto max-h-[92dvh] w-full max-w-none overflow-hidden rounded-t-modal border border-line bg-white p-0 text-ink shadow-[0_16px_32px_rgba(15,23,42,0.18)] " +
        "backdrop:bg-[#0f172a]/45 backdrop:backdrop-blur-[2px] open:animate-[sf-pop_160ms_ease-out] " +
        "sm:m-auto sm:max-h-[88dvh] sm:w-[min(640px,calc(100vw-48px))] sm:rounded-card"
      }
    >
      {open && (
        <div className="flex max-h-[inherit] flex-col">
          <header className="flex items-start justify-between gap-4 px-5 pb-2 pt-5 sm:px-6 sm:pt-6">
            <span className="flex flex-col">
              {eyebrow && (
                <small className="text-[11px] font-extrabold uppercase tracking-[0.06em] text-[#94a3b8]">{eyebrow}</small>
              )}
              <h2 id="sf-dialog-title" className="mt-1 text-lg font-bold tracking-[-0.015em]">
                {title}
              </h2>
            </span>
            <button
              type="button"
              onClick={onClose}
              disabled={busy}
              aria-label="Close"
              className="-mr-2 grid h-10 w-10 place-items-center rounded-[10px] text-muted hover:bg-surface-2 focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 disabled:opacity-50"
            >
              <Icon name="close" size={18} />
            </button>
          </header>
          <div className="overflow-y-auto px-5 py-4 sm:px-6">{children}</div>
          {footer && (
            <footer className="flex flex-col-reverse gap-2.5 border-t border-line px-5 py-4 sm:flex-row sm:justify-end sm:px-6">
              {footer}
            </footer>
          )}
        </div>
      )}
    </dialog>
  );
}
