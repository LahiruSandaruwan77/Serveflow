import type { ReactNode } from "react";

import { cn } from "@/lib/cn";

import { Icon } from "./Icon";

/*
 * Inline form/page message, following the Demo UI toast pattern (`.toast`: tinted icon disc,
 * bold title, muted body). Always rendered so screen readers announce changes (`aria-live`).
 */
const tones = {
  error: { box: "border-[#fecaca] bg-[#fef2f2]", icon: "bg-[#fee2e2] text-error", name: "alert" },
  warning: { box: "border-[#fde68a] bg-[#fffbeb]", icon: "bg-[#fef3c7] text-warning", name: "alert" },
  info: { box: "border-[#bfdbfe] bg-brand-subtle", icon: "bg-brand-soft text-brand", name: "info" },
  success: { box: "border-[#bbf7d0] bg-[#f0fdf4]", icon: "bg-[#dcfce7] text-success", name: "check" },
} as const;

export function FormAlert({
  tone = "error",
  title,
  children,
  className,
}: {
  tone?: keyof typeof tones;
  title?: ReactNode;
  children?: ReactNode;
  className?: string;
}) {
  const t = tones[tone];
  const hasContent = Boolean(title || children);
  return (
    <div role={tone === "error" ? "alert" : "status"} aria-live={tone === "error" ? "assertive" : "polite"}>
      {hasContent && (
        <div className={cn("flex items-start gap-3 rounded-control border p-3", t.box, className)}>
          <i className={cn("grid h-7 w-7 shrink-0 place-items-center rounded-full", t.icon)}>
            <Icon name={t.name} size={15} />
          </i>
          <div className="min-w-0 pt-0.5 text-sm">
            {title && <p className="font-semibold text-ink">{title}</p>}
            {children && <div className={cn("text-muted", Boolean(title) && "mt-0.5")}>{children}</div>}
          </div>
        </div>
      )}
    </div>
  );
}
