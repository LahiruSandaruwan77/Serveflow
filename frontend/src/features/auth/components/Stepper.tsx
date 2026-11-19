import { Icon } from "@/components/ui/Icon";
import { cn } from "@/lib/cn";

/**
 * Progress stepper ported from design/demo-ui AUTH-04 (`.stepper`): numbered circles joined by
 * lines, done steps filled with a check. Labels show from the sm breakpoint; phones get a
 * "Step 2 of 4" line instead.
 */
export function Stepper({ steps, current }: { steps: string[]; current: number }) {
  return (
    <div>
      <p className="mb-3 text-[13px] font-semibold text-muted sm:hidden">
        Step {current + 1} of {steps.length} · <span className="text-ink">{steps[current]}</span>
      </p>
      <ol className="flex items-start" aria-label="Registration progress">
        {steps.map((label, index) => {
          const done = index < current;
          const active = index === current;
          return (
            <li key={label} className={cn("flex items-start", index < steps.length - 1 && "flex-1")}>
              <div className="flex flex-col items-center gap-2">
                <span
                  aria-current={active ? "step" : undefined}
                  className={cn(
                    "grid h-8 w-8 place-items-center rounded-full border text-[13px] font-bold transition-colors duration-200",
                    done || active ? "border-brand bg-brand text-white" : "border-[#cbd5e1] bg-white text-[#94a3b8]",
                    active && "shadow-[0_0_0_4px_rgba(37,99,235,0.14)]",
                  )}
                >
                  {done ? <Icon name="check" size={15} /> : index + 1}
                  <span className="sr-only">
                    {label}
                    {done ? " (done)" : active ? " (current)" : ""}
                  </span>
                </span>
                <span
                  aria-hidden
                  className={cn(
                    "hidden whitespace-nowrap text-xs font-semibold sm:block",
                    active ? "text-ink" : done ? "text-brand" : "text-[#94a3b8]",
                  )}
                >
                  {label}
                </span>
              </div>
              {index < steps.length - 1 && (
                <i
                  aria-hidden
                  className={cn("mx-2 mt-4 h-px flex-1 transition-colors duration-200", done ? "bg-brand" : "bg-[#cbd5e1]")}
                />
              )}
            </li>
          );
        })}
      </ol>
    </div>
  );
}
