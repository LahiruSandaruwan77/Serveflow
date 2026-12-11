"use client";

import { useCallback, useEffect, useRef, useState } from "react";

/*
 * Copying a link to the clipboard. The Clipboard API needs a secure context (HTTPS or
 * localhost) and may be refused; callers then show the link in a visible read-only field for
 * the person to select and copy themselves. Nothing is logged.
 */

export type CopyState = "idle" | "copied" | "failed";

type ClipboardLike = Pick<Clipboard, "writeText">;

/** Whether this browser offers the Clipboard API here. */
export function clipboardAvailable(): boolean {
  return typeof navigator !== "undefined" && Boolean(navigator.clipboard?.writeText) && globalThis.isSecureContext !== false;
}

/** Writes `text`; true when it worked, false when the API is missing or refuses. */
export async function copyText(text: string, clipboard: ClipboardLike | undefined): Promise<boolean> {
  if (!clipboard?.writeText) return false;
  try {
    await clipboard.writeText(text);
    return true;
  } catch {
    return false;
  }
}

/** `copy(text)` and its state; "copied" falls back to "idle" after `resetMs`. */
export function useCopyToClipboard(resetMs = 2500) {
  const [state, setState] = useState<CopyState>("idle");
  const timer = useRef<number | undefined>(undefined);

  useEffect(() => () => window.clearTimeout(timer.current), []);

  const copy = useCallback(
    async (text: string) => {
      const ok = clipboardAvailable() && (await copyText(text, navigator.clipboard));
      setState(ok ? "copied" : "failed");
      window.clearTimeout(timer.current);
      if (ok) timer.current = window.setTimeout(() => setState("idle"), resetMs);
      return ok;
    },
    [resetMs],
  );

  const reset = useCallback(() => {
    window.clearTimeout(timer.current);
    setState("idle");
  }, []);

  return { state, copy, reset };
}
