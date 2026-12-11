"use client";

import { useId, type ReactNode } from "react";

import { cn } from "@/lib/cn";

import { Icon } from "./Icon";

/**
 * Checkbox row ported from design/demo-ui `FormLibrary` (`.ds-check`): a bordered row whose label
 * and box share one large target (at least 52px), brand fill when checked. A native checkbox
 * underneath keeps keyboard, form and screen-reader behaviour.
 */
export function Checkbox({
  checked,
  onChange,
  label,
  hint,
  disabled = false,
  name,
  value,
  className,
}: {
  checked: boolean;
  onChange: (checked: boolean) => void;
  label: ReactNode;
  hint?: ReactNode;
  disabled?: boolean;
  name?: string;
  value?: string;
  className?: string;
}) {
  const id = useId();
  return (
    <label
      htmlFor={id}
      className={cn(
        "relative flex min-h-[52px] cursor-pointer items-center gap-3 rounded-[11px] border px-3 py-2.5 transition-colors",
        checked ? "border-[#bfdbfe] bg-brand-subtle" : "border-line bg-white hover:bg-[#fbfcfe]",
        "has-[:focus-visible]:ring-[3px] has-[:focus-visible]:ring-brand-accent/30",
        disabled && "cursor-not-allowed opacity-60",
        className,
      )}
    >
      <input
        id={id}
        type="checkbox"
        name={name}
        value={value}
        checked={checked}
        disabled={disabled}
        onChange={(event) => onChange(event.target.checked)}
        aria-describedby={hint ? `${id}-hint` : undefined}
        className="peer sr-only"
      />
      <i
        aria-hidden
        className={cn(
          "grid h-5 w-5 shrink-0 place-items-center rounded-[5px] border transition-colors",
          checked ? "border-brand bg-brand text-white" : "border-[#cbd5e1] bg-white text-transparent",
        )}
      >
        <Icon name="check" size={14} />
      </i>
      <span className="flex min-w-0 flex-col">
        <b className="truncate text-sm font-semibold text-ink">{label}</b>
        {hint && (
          <small id={`${id}-hint`} className="mt-0.5 text-[13px] text-muted">
            {hint}
          </small>
        )}
      </span>
    </label>
  );
}
