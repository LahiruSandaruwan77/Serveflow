import type { ReactNode } from "react";

import { Skeleton } from "@/components/ui/Skeleton";
import { cn } from "@/lib/cn";

/*
 * Page frames for the auth screens, ported from design/demo-ui `Auth` (`.auth-card`).
 * Phones get the card edge to edge; from the sm breakpoint it floats on the canvas.
 */

export function AuthPage({ children, wide = false }: { children: ReactNode; wide?: boolean }) {
  return (
    <main
      className={cn(
        // Safe-area padding keeps the card clear of the notch and home bar when installed as an app.
        "flex min-h-dvh justify-center bg-canvas pb-[env(safe-area-inset-bottom)] pt-[env(safe-area-inset-top)] sm:items-center sm:px-6 sm:py-10",
        wide ? "sm:py-12" : "",
      )}
    >
      {children}
    </main>
  );
}

export function AuthCard({
  children,
  tone = "light",
  width = "sm",
  className,
}: {
  children: ReactNode;
  tone?: "light" | "dark";
  width?: "sm" | "lg";
  className?: string;
}) {
  return (
    <div
      className={cn(
        "w-full px-5 pb-10 pt-8 sm:rounded-modal sm:px-10 sm:py-10",
        width === "sm" ? "sm:max-w-[460px]" : "sm:max-w-[720px]",
        tone === "dark"
          ? "bg-[#0f172a] text-white sm:shadow-[0_24px_60px_rgba(15,23,42,0.28)]"
          : "border-line bg-white sm:border sm:shadow-card",
        className,
      )}
    >
      {children}
    </div>
  );
}

export function AuthHeading({
  title,
  description,
  tone = "light",
}: {
  title: string;
  description?: ReactNode;
  tone?: "light" | "dark";
}) {
  return (
    <div className="mb-7">
      <h1 className="text-[26px] font-bold leading-tight tracking-[-0.025em] sm:text-[28px]">{title}</h1>
      {description && (
        <p className={cn("mt-2 text-[15px] leading-relaxed", tone === "dark" ? "text-[#94a3b8]" : "text-muted")}>
          {description}
        </p>
      )}
    </div>
  );
}

/**
 * Loading state while the session is restored or a redirect is in progress: the login card's
 * shape in skeleton blocks (logo, heading, two fields, button), on the same dark card, so the form
 * appears in place. New, follows design/demo-ui `.page-skeleton`.
 */
export function AuthLoading({ label }: { label: string }) {
  return (
    <AuthPage>
      <AuthCard tone="dark" className="flex min-h-dvh flex-col sm:min-h-[560px]">
        <div role="status" aria-label={label} className="flex flex-1 flex-col">
          <div className="flex items-center gap-2.5">
            <Skeleton tone="dark" className="h-8 w-8 rounded-[9px]" />
            <Skeleton tone="dark" className="h-5 w-28" />
          </div>
          <div className="my-auto w-full pt-12 sm:pt-10">
            <Skeleton tone="dark" className="mb-7 h-8 w-48 rounded-lg" />
            <div className="flex flex-col gap-4">
              {Array.from({ length: 2 }, (_, i) => (
                <div key={i} className="flex flex-col gap-2">
                  <Skeleton tone="dark" className="h-3.5 w-24" />
                  <Skeleton tone="dark" className="h-12 w-full rounded-control" />
                </div>
              ))}
              <Skeleton tone="dark" className="mt-2 h-12 w-full rounded-control" />
            </div>
            <Skeleton tone="dark" className="mx-auto mt-6 h-3.5 w-56" />
          </div>
        </div>
      </AuthCard>
    </AuthPage>
  );
}
