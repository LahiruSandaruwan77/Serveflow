import type { ReactNode } from "react";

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

/** Full-card loading state while the session is restored or a redirect is in progress. */
export function AuthLoading({ label }: { label: string }) {
  return (
    <AuthPage>
      <div role="status" className="flex min-h-dvh flex-col items-center justify-center gap-3 text-muted sm:min-h-0">
        <span className="h-8 w-8 animate-spin rounded-full border-[3px] border-brand-soft border-t-brand" aria-hidden />
        <span className="text-sm font-medium">{label}</span>
      </div>
    </AuthPage>
  );
}
