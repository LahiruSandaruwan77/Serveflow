import type { ReactNode } from "react";

import { cn } from "@/lib/cn";

/**
 * Page title block inside the dashboard canvas (design/demo-ui `.phase-title` pattern). The sticky
 * header already shows the page name on every screen size, so by default the heading is kept for
 * screen readers only and the block holds just the page actions (right-aligned). Pass `showTitle`
 * when the heading says more than the page name (e.g. "Welcome, Kasun").
 */
export function PageHeader({
  title,
  actions,
  showTitle = false,
}: {
  title: string;
  actions?: ReactNode;
  showTitle?: boolean;
}) {
  if (!showTitle) {
    return (
      <div className="mb-5 flex justify-end gap-2.5 compact:mb-0">
        <h1 className="sr-only">{title}</h1>
        {actions}
      </div>
    );
  }
  return (
    <div className="mb-5 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
      <div className="min-w-0">
        <h1 className="text-[24px] font-bold leading-tight tracking-[-0.03em] text-ink sm:text-[28px]">{title}</h1>
      </div>
      {actions && <div className={cn("flex shrink-0 gap-2.5")}>{actions}</div>}
    </div>
  );
}
