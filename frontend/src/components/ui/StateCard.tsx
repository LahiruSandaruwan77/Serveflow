import type { ReactNode } from "react";

import { cn } from "@/lib/cn";

import { Icon, type IconName } from "./Icon";

/*
 * Empty, error and restricted states ported from design/demo-ui `DashboardStates`
 * (`.dashboard-empty-state`, `.dashboard-error-state`, `.dashboard-restricted-state`).
 */
const tones = {
  brand: "bg-brand-subtle text-brand",
  error: "bg-[#fee2e2] text-error",
  warning: "bg-[#fef3c7] text-warning",
} as const;

export function StateCard({
  icon,
  tone = "brand",
  title,
  children,
  actions,
  footnote,
  className,
  headingLevel = 2,
}: {
  icon: IconName;
  tone?: keyof typeof tones;
  title: string;
  children?: ReactNode;
  actions?: ReactNode;
  footnote?: ReactNode;
  className?: string;
  headingLevel?: 1 | 2 | 3;
}) {
  const Heading = `h${headingLevel}` as const;
  return (
    <section
      className={cn(
        "flex flex-col items-center rounded-2xl border border-line bg-white px-6 py-10 text-center shadow-card sm:px-10",
        className,
      )}
    >
      <i className={cn("grid h-14 w-14 place-items-center rounded-[14px]", tones[tone])}>
        <Icon name={icon} size={22} />
      </i>
      <Heading className="mt-4 text-lg font-bold tracking-[-0.015em] text-ink">{title}</Heading>
      {children && <div className="mt-1.5 max-w-md text-[15px] leading-relaxed text-muted">{children}</div>}
      {actions && <div className="mt-6 flex flex-col gap-2.5 sm:flex-row">{actions}</div>}
      {footnote && <small className="mt-5 text-[13px] text-[#94a3b8]">{footnote}</small>}
    </section>
  );
}

/** Skeleton block for loading states (`.dashboard-loading-state`). */
export function Skeleton({ className }: { className?: string }) {
  return <i aria-hidden className={cn("block animate-pulse rounded-lg bg-line", className)} />;
}
