"use client";

import { useEffect, useState } from "react";

/**
 * Keeps an element mounted while its exit animation plays. Enter animations come from CSS
 * `@starting-style`; exit animations run on `data-state="closed"` for `exitMs`, then the element
 * unmounts. Interruptible: reopening during the exit simply switches the state back.
 */
export function usePresence(open: boolean, exitMs: number): { mounted: boolean; state: "open" | "closed" } {
  const [mounted, setMounted] = useState(open);
  // Mount immediately on open (state adjusted during render, no extra effect pass).
  if (open && !mounted) setMounted(true);

  useEffect(() => {
    if (open) return;
    const timer = window.setTimeout(() => setMounted(false), prefersReducedMotion() ? 0 : exitMs);
    return () => window.clearTimeout(timer);
  }, [open, exitMs]);

  return { mounted: open || mounted, state: open ? "open" : "closed" };
}

export function prefersReducedMotion(): boolean {
  return typeof window !== "undefined" && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}
