import type { ReactNode } from "react";

import { cn } from "@/lib/cn";

export type StatusTone =
  | "neutral"
  | "success"
  | "warning"
  | "error"
  | "blue"
  | "indigo"
  | "orange"
  | "complete"
  | "refund";

/* Ported from design/demo-ui `StatusPill` / `.status-pill`. */
const tones: Record<StatusTone, string> = {
  neutral: "bg-[#f1f5f9] text-[#475569]",
  success: "bg-[#dcfce7] text-[#166534]",
  warning: "bg-[#fef3c7] text-[#92400e]",
  error: "bg-[#fee2e2] text-[#991b1b]",
  blue: "bg-brand-soft text-brand-hover",
  indigo: "bg-[#e0e7ff] text-[#4338ca]",
  orange: "bg-[#ffedd5] text-[#9a3412]",
  complete: "bg-[#d1fae5] text-[#065f46]",
  refund: "bg-[#f3e8ff] text-[#6b21a8]",
};

export function StatusPill({
  tone = "neutral",
  size = "md",
  dot = false,
  children,
  className,
}: {
  tone?: StatusTone;
  size?: "sm" | "md";
  dot?: boolean;
  children: ReactNode;
  className?: string;
}) {
  return (
    <span
      className={cn(
        "inline-flex w-max items-center gap-1.5 whitespace-nowrap rounded-full font-bold uppercase tracking-[0.02em]",
        size === "sm" ? "min-h-6 px-2 text-[11px]" : "min-h-7 px-2.5 text-xs",
        tones[tone],
        className,
      )}
    >
      {dot && <i aria-hidden className="h-1.5 w-1.5 rounded-full bg-current" />}
      {children}
    </span>
  );
}
