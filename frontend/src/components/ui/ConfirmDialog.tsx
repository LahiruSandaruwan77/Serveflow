"use client";

import type { ReactNode } from "react";

import { Button } from "./Button";
import { Dialog } from "./Dialog";
import { FormAlert } from "./FormAlert";
import type { IconName } from "./Icon";

/**
 * Confirmation before a change that is hard to undo by accident, ported from design/demo-ui
 * `DialogLibrary` (`.dialog-demo.confirm` and `.dialog-demo.destructive`): tinted icon tile,
 * eyebrow, question as the title, what happens in the body, then "keep" and the action. Built on
 * `Dialog`, so it is a bottom sheet on phones and Escape is ignored while the request runs.
 */
export function ConfirmDialog({
  open,
  onClose,
  onConfirm,
  title,
  children,
  confirmLabel,
  pendingLabel,
  cancelLabel = "Cancel",
  destructive = false,
  icon = destructive ? "alert" : "info",
  pending = false,
  error,
}: {
  open: boolean;
  onClose: () => void;
  onConfirm: () => void;
  title: string;
  /** What changes and what stays. */
  children: ReactNode;
  confirmLabel: string;
  pendingLabel?: string;
  cancelLabel?: string;
  destructive?: boolean;
  icon?: IconName;
  pending?: boolean;
  /** A failed attempt, shown above the text (aria-live). */
  error?: string | null;
}) {
  return (
    <Dialog
      open={open}
      onClose={onClose}
      busy={pending}
      title={title}
      eyebrow={destructive ? "Please confirm" : "Confirmation"}
      icon={icon}
      iconTone={destructive ? "destructive" : "brand"}
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={pending}>
            {cancelLabel}
          </Button>
          <Button
            variant={destructive ? "destructive" : "primary"}
            onClick={onConfirm}
            pending={pending}
            pendingLabel={pendingLabel}
          >
            {confirmLabel}
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-3 text-[15px] leading-relaxed text-muted">
        <FormAlert tone="error">{error}</FormAlert>
        {children}
      </div>
    </Dialog>
  );
}
