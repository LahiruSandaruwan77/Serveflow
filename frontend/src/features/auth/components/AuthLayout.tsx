"use client";

import type { ReactNode } from "react";

import { Skeleton } from "@/components/ui/Skeleton";

import { useAuthFramePlain } from "./AuthFrame";

/*
 * Pieces for the auth screens inside `AuthFrame` (the (auth) layout): a form heading and the
 * loading skeleton. The frame itself (panel, band, card, footer) lives in AuthFrame.
 */

export function AuthHeading({ title, description }: { title: string; description?: ReactNode }) {
  return (
    <div className="mb-7">
      <h1 className="text-[26px] font-bold leading-tight tracking-[-0.025em] text-ink sm:text-[28px]">{title}</h1>
      {description && <p className="mt-2 text-[15px] leading-relaxed text-muted">{description}</p>}
    </div>
  );
}

/**
 * Loading state while the session is restored or a redirect runs: the login form's shape in
 * skeleton blocks, so the real form appears in place. New, follows design/demo-ui `.page-skeleton`.
 */
export function AuthLoading({ label }: { label: string }) {
  useAuthFramePlain();
  return (
    <div role="status" aria-label={label}>
      <Skeleton className="mb-7 h-8 w-48 rounded-lg" />
      <div className="flex flex-col gap-4">
        {Array.from({ length: 2 }, (_, i) => (
          <div key={i} className="flex flex-col gap-2">
            <Skeleton className="h-3.5 w-24" />
            <Skeleton className="h-12 w-full rounded-control" />
          </div>
        ))}
        <Skeleton className="mt-2 h-12 w-full rounded-control" />
      </div>
    </div>
  );
}
