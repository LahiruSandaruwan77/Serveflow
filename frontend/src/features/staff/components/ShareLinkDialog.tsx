"use client";

import { useCallback, useEffect, useRef, useState } from "react";

import { Button } from "@/components/ui/Button";
import { Dialog } from "@/components/ui/Dialog";
import { TextField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { formatDateTime } from "@/lib/timezone";
import { useCopyToClipboard } from "@/lib/useCopyToClipboard";

/*
 * Shows a single-use link once, to copy and share (FR-074 invitations, FR-075 reset links). New,
 * follows design/demo-ui `States` → "Invitation created" (`.system-state.success` with "Copy link")
 * inside the `DialogLibrary` modal. The link lives only in `useShareLink`'s state while the dialog
 * is open: never in storage, the URL, a toast or a log, and it is cleared when the dialog closes
 * and when the page unmounts.
 */

export type SharedLink = {
  url: string;
  expiresAt: string;
  /** "Invitation link" or "Password reset link". */
  title: string;
  /** Who it is for, e.g. their email or name. */
  recipient: string;
  /** One line on what the link does. */
  summary: string;
};

/** Matches `Dialog`'s exit animation, so the content stays while the sheet slides away. */
const CLEAR_AFTER_MS = 350;

export function useShareLink() {
  const [link, setLink] = useState<SharedLink | null>(null);
  const [open, setOpen] = useState(false);
  const timer = useRef<number | undefined>(undefined);

  const show = useCallback((next: SharedLink) => {
    window.clearTimeout(timer.current);
    setLink(next);
    setOpen(true);
  }, []);

  const close = useCallback(() => {
    setOpen(false);
    window.clearTimeout(timer.current);
    timer.current = window.setTimeout(() => setLink(null), CLEAR_AFTER_MS);
  }, []);

  // Leaving the page drops the link with the component; also stop a pending clear.
  useEffect(() => () => window.clearTimeout(timer.current), []);

  return { link, open, show, close };
}

export function ShareLinkDialog({
  link,
  open,
  onClose,
}: {
  link: SharedLink | null;
  open: boolean;
  onClose: () => void;
}) {
  const { state, copy, reset } = useCopyToClipboard();
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!open) reset();
  }, [open, reset]);

  const selectLink = () => inputRef.current?.select();

  const onCopy = async () => {
    if (!link) return;
    const ok = await copy(link.url);
    if (!ok) {
      inputRef.current?.focus();
      selectLink();
    }
  };

  return (
    <Dialog
      open={open && link !== null}
      onClose={onClose}
      icon="check"
      eyebrow={link?.recipient}
      title={link?.title ?? "Link"}
      footer={<Button onClick={onClose}>Done</Button>}
    >
      {link && (
        <div className="flex flex-col gap-4">
          <FormAlert tone="success">{link.summary}</FormAlert>
          <div className="flex flex-col gap-2 sm:flex-row sm:items-end">
            <TextField
              ref={inputRef}
              label="Link"
              value={link.url}
              readOnly
              spellCheck={false}
              onFocus={selectLink}
              onClick={selectLink}
              containerClassName="min-w-0 flex-1"
              className="font-mono text-[13px] sm:text-[13px]"
            />
            <Button
              icon={state === "copied" ? "check" : "copy"}
              onClick={() => void onCopy()}
              variant={state === "copied" ? "secondary" : "primary"}
              className="shrink-0"
            >
              {state === "copied" ? "Copied" : "Copy link"}
            </Button>
          </div>
          <p aria-live="polite" className="text-[13px] text-muted">
            {state === "failed"
              ? "Copying isn't available in this browser. The link is selected: copy it from the field."
              : state === "copied"
                ? "Link copied."
                : null}
          </p>
          <dl className="grid grid-cols-[auto_1fr] gap-x-3 text-sm">
            <dt className="text-muted">Works until</dt>
            <dd className="text-ink">
              <time dateTime={link.expiresAt}>{formatDateTime(link.expiresAt)}</time>
            </dd>
          </dl>
          <p className="rounded-control border border-dashed border-line bg-surface-2 px-3 py-2.5 text-[13px] leading-relaxed text-muted">
            This link is shown only now. Share it with the person, for example on WhatsApp. If you lose it, create a new
            one.
          </p>
        </div>
      )}
    </Dialog>
  );
}
