import { cn } from "@/lib/cn";

/** Ported from design/demo-ui `.ds-spinner`. Decorative; pair it with visible or sr-only text. */
export function Spinner({ className }: { className?: string }) {
  return (
    <span
      aria-hidden
      className={cn(
        "inline-block h-4 w-4 animate-spin rounded-full border-2 border-current border-t-transparent opacity-80",
        className,
      )}
    />
  );
}
