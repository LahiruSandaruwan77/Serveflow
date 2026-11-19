import type { ReactNode } from "react";

import { Logo } from "@/components/ui/Logo";
import { Skeleton } from "@/components/ui/Skeleton";
import { cn } from "@/lib/cn";

/*
 * Split-screen frame for every auth screen. It follows the design/demo-ui `Auth` cards: the dark
 * AUTH-01 login panel and the white AUTH-04 form card, side by side.
 * - From 768px: a dark navy panel on the left (logo, then `aside`), sticky so only the form
 *   column scrolls; the form sits centred on white on the right.
 * - Phones: the panel becomes a dark band on top (logo, `bandEnd`, then `band`) with the canvas
 *   curve under it, and the form fills the width below.
 * - "Powered by Serveflow" sits at the bottom of the form column.
 */

export function AuthSplit({
  aside,
  band,
  bandEnd,
  width = "sm",
  children,
}: {
  /** Desktop and tablet panel content, under the logo. */
  aside?: ReactNode;
  /** Phone band content under the logo row (e.g. step progress). */
  band?: ReactNode;
  /** Phone band, right of the logo (e.g. a "Log in" link). */
  bandEnd?: ReactNode;
  width?: "sm" | "lg";
  children: ReactNode;
}) {
  return (
    <main className="flex min-h-dvh flex-col bg-white md:grid md:grid-cols-[minmax(280px,36%)_1fr] lg:grid-cols-[440px_1fr]">
      <aside className="rounded-b-[var(--sf-dashboard-canvas-radius)] bg-[#0f172a] px-5 pb-6 pt-[calc(env(safe-area-inset-top)+1.25rem)] text-white md:sticky md:top-0 md:flex md:h-dvh md:flex-col md:rounded-none md:px-10 md:pb-10 md:pt-10">
        <div className="flex items-center justify-between gap-4">
          <Logo tone="light" />
          {bandEnd && <div className="md:hidden">{bandEnd}</div>}
        </div>
        {band && <div className="mt-5 md:hidden">{band}</div>}
        {aside && <div className="hidden md:my-auto md:block">{aside}</div>}
      </aside>

      <section className="@container flex flex-1 flex-col px-5 pb-[calc(env(safe-area-inset-bottom)+1.25rem)] pt-8 md:min-h-dvh md:px-10 md:pb-6 md:pt-12">
        <div className={cn("mx-auto w-full md:my-auto", width === "sm" ? "max-w-[400px]" : "max-w-[560px]")}>{children}</div>
        <p className="mt-auto pt-10 text-center text-xs text-[#94a3b8]">
          Powered by <span className="font-semibold text-muted">Serveflow</span>
        </p>
      </section>
    </main>
  );
}

/** One short line for the dark panel. */
export function AuthAsideTitle({ children }: { children: ReactNode }) {
  return <p className="max-w-[18ch] text-[30px] font-bold leading-[1.15] tracking-[-0.03em] text-white">{children}</p>;
}

export function AuthHeading({ title, description }: { title: string; description?: ReactNode }) {
  return (
    <div className="mb-7">
      <h1 className="text-[26px] font-bold leading-tight tracking-[-0.025em] text-ink sm:text-[28px]">{title}</h1>
      {description && <p className="mt-2 text-[15px] leading-relaxed text-muted">{description}</p>}
    </div>
  );
}

/**
 * Loading state while the session is restored or a redirect runs: the split frame with the login
 * form's shape in skeleton blocks, so the real form appears in place. New, follows design/demo-ui
 * `.page-skeleton`.
 */
export function AuthLoading({ label }: { label: string }) {
  return (
    <AuthSplit aside={<Skeleton tone="dark" className="h-24 w-64 rounded-xl" />}>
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
        <Skeleton className="mx-auto mt-6 h-3.5 w-56" />
      </div>
    </AuthSplit>
  );
}
