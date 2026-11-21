import { cn } from "@/lib/cn";

/**
 * Skeleton block ported from design/demo-ui `.card-skeleton` / `.table-skeleton` /
 * `.page-skeleton` (#e2e8f0 block, #f1f5f9 shimmer; `.sf-skeleton` in globals.css). Size and
 * radius come from `className`. Decorative: wrap a group of them in an element with
 * `role="status"` and a label.
 */
export function Skeleton({ className, tone = "light" }: { className?: string; tone?: "light" | "dark" }) {
  return <i aria-hidden data-tone={tone} className={cn("sf-skeleton block rounded-[5px]", className)} />;
}
