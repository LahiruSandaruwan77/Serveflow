import { cn } from "@/lib/cn";

/** Serveflow wordmark ported from design/demo-ui (`Logo`, `.logo`). */
export function Logo({
  tone = "dark",
  markOnly = false,
  className,
}: {
  tone?: "dark" | "light";
  /** Just the bars mark, without the "serveflow" wordmark. */
  markOnly?: boolean;
  className?: string;
}) {
  return (
    <span
      className={cn(
        "inline-flex items-center gap-2.5",
        tone === "dark" ? "text-ink" : "text-white",
        className,
      )}
    >
      <i
        aria-hidden
        className="flex h-8 w-8 -rotate-[4deg] items-end gap-[3px] rounded-[9px] bg-brand p-[7px]"
      >
        <b className="h-[9px] w-[5px] rounded bg-white/70" />
        <b className="h-[18px] w-[5px] rounded bg-white" />
        <b className="h-[13px] w-[5px] rounded bg-white/85" />
      </i>
      {!markOnly && <strong className="text-[22px] font-bold tracking-[-0.035em]">serveflow</strong>}
    </span>
  );
}
