"use client";

import { useId, type ReactNode } from "react";

import { cn } from "@/lib/cn";

/**
 * On/off setting ported from design/demo-ui `FormLibrary` (`.ds-switch`): a bordered row with a
 * bold label, a muted hint and the track on the right (brand when on). A real
 * `<button role="switch">`, so Space and Enter toggle it and screen readers announce the state.
 * The whole row is the touch target (at least 52px, as in the design).
 */
export function Switch({
  checked,
  onChange,
  label,
  hint,
  disabled = false,
  name,
  className,
}: {
  checked: boolean;
  onChange: (checked: boolean) => void;
  label: string;
  /** Muted line under the label, e.g. why the switch is disabled. */
  hint?: ReactNode;
  disabled?: boolean;
  name?: string;
  className?: string;
}) {
  const id = useId();
  return (
    <button
      type="button"
      role="switch"
      name={name}
      aria-checked={checked}
      aria-labelledby={`${id}-label`}
      aria-describedby={hint ? `${id}-hint` : undefined}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      className={cn(
        "flex min-h-[52px] w-full items-center gap-3 rounded-[11px] border border-line bg-white px-3 py-2.5 text-left",
        "transition-[border-color,box-shadow] duration-150 focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30",
        "disabled:cursor-not-allowed disabled:bg-[#f8fafc]",
        className,
      )}
    >
      <span className="flex min-w-0 flex-1 flex-col">
        <b id={`${id}-label`} className={cn("text-sm font-semibold", disabled ? "text-[#94a3b8]" : "text-ink")}>
          {label}
        </b>
        {hint && (
          <small id={`${id}-hint`} className="mt-0.5 text-[13px] text-muted">
            {hint}
          </small>
        )}
      </span>
      <i
        aria-hidden
        className={cn(
          "relative h-[26px] w-[46px] shrink-0 rounded-full transition-colors duration-200",
          checked ? "bg-brand" : "bg-[#cbd5e1]",
          disabled && "opacity-60",
        )}
      >
        <i
          className={cn(
            "absolute left-[3px] top-[3px] h-5 w-5 rounded-full bg-white shadow-[0_1px_2px_rgba(15,23,42,0.2)]",
            "transition-transform duration-200 ease-sf-out motion-reduce:transition-none",
            checked && "translate-x-5",
          )}
        />
      </i>
    </button>
  );
}
