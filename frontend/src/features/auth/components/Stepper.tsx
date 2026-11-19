import { Icon } from "@/components/ui/Icon";
import { cn } from "@/lib/cn";

/*
 * Registration progress, from design/demo-ui AUTH-04 (`.stepper`), placed by AuthFrame:
 * - `StepList`: the desktop panel's vertical list. Done steps get a check that pops in;
 *   the line between steps fills downward.
 * - `StepProgress`: "Step 2 of 4" and a bar that fills to the right; dark on the phone band,
 *   `tone="light"` inside the tablet card.
 * Both move with transform and opacity only, and stop under prefers-reduced-motion.
 */

export function StepList({ steps, current }: { steps: string[]; current: number }) {
  return (
    <ol aria-label="Registration progress" className="flex flex-col">
      {steps.map((label, index) => {
        const done = index < current;
        const active = index === current;
        const last = index === steps.length - 1;
        return (
          <li key={label} className="flex gap-4">
            <div className="flex flex-col items-center">
              <span
                aria-current={active ? "step" : undefined}
                className={cn(
                  "grid h-9 w-9 shrink-0 place-items-center rounded-full border text-sm font-bold",
                  "transition-[background-color,border-color,color,box-shadow] duration-200 ease-sf-out",
                  done && "border-brand bg-brand text-white",
                  active && "border-brand-accent bg-[#16243a] text-white shadow-[0_0_0_4px_rgba(59,130,246,0.25)]",
                  !done && !active && "border-[#334155] text-[#64748b]",
                )}
              >
                {done ? (
                  <Icon key="check" name="check" size={16} className="sf-pop-in" />
                ) : (
                  <span key="num">{index + 1}</span>
                )}
              </span>
              {!last && (
                <span aria-hidden className="relative my-1.5 w-0.5 flex-1 overflow-hidden rounded-full bg-[#1e293b]">
                  <span
                    className={cn(
                      "absolute inset-0 origin-top bg-brand transition-transform duration-[var(--sf-duration-rail)] ease-sf-drawer",
                      done ? "scale-y-100" : "scale-y-0",
                    )}
                  />
                </span>
              )}
            </div>
            <div className={cn("pt-1.5", !last && "pb-8")}>
              <b
                className={cn(
                  "block text-[15px] font-semibold transition-colors duration-200",
                  active ? "text-white" : done ? "text-[#cbd5e1]" : "text-[#64748b]",
                )}
              >
                {label}
              </b>
              <span className="sr-only">{done ? " (done)" : active ? " (current)" : ""}</span>
            </div>
          </li>
        );
      })}
    </ol>
  );
}

export function StepProgress({
  steps,
  current,
  tone = "dark",
}: {
  steps: string[];
  current: number;
  tone?: "dark" | "light";
}) {
  const light = tone === "light";
  return (
    <div>
      <p className={cn("text-[13px] font-semibold", light ? "text-muted" : "text-[#94a3b8]")}>
        Step {current + 1} of {steps.length} ·{" "}
        <span className={light ? "text-ink" : "text-white"}>{steps[current]}</span>
      </p>
      <div
        role="progressbar"
        aria-label="Registration progress"
        aria-valuemin={1}
        aria-valuemax={steps.length}
        aria-valuenow={current + 1}
        className={cn("mt-2.5 h-1.5 overflow-hidden rounded-full", light ? "bg-surface-2" : "bg-white/10")}
      >
        <span
          className="block h-full origin-left rounded-full bg-brand-accent transition-transform duration-[var(--sf-duration-rail)] ease-sf-drawer"
          style={{ transform: `scaleX(${(current + 1) / steps.length})` }}
        />
      </div>
    </div>
  );
}
