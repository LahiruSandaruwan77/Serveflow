import type { ReactNode } from "react";

import { cn } from "@/lib/cn";

/**
 * Page title block inside the dashboard canvas (design/demo-ui `.phase-title` pattern). Below 1024px
 * the sticky header already shows the page title, so the heading is kept for screen readers only;
 * pass `titleOnMobile` when the heading says something the header does not.
 */
export function PageHeader({
  title,
  actions,
  titleOnMobile = false,
}: {
  title: string;
  actions?: ReactNode;
  titleOnMobile?: boolean;
}) {
  return (
    <div className={cn("mb-5 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between", !titleOnMobile && "max-lg:mb-0")}>
      <div className={cn("min-w-0", !titleOnMobile && "max-lg:sr-only")}>
        <h1 className="text-[24px] font-bold leading-tight tracking-[-0.03em] text-ink sm:text-[28px]">{title}</h1>
      </div>
      {actions && <div className="flex shrink-0 gap-2.5">{actions}</div>}
    </div>
  );
}
