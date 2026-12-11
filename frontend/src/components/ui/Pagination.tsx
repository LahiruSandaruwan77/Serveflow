import { cn } from "@/lib/cn";
import { paginationRange, rangeText, type PageInfo } from "@/lib/pagination";

import { Icon } from "./Icon";

/**
 * Table footer pager ported from design/demo-ui `TableLibrary` (`.ds-pagination`: square page
 * buttons, the current one filled with brand, "‹" and "›") with "Showing x to y of total" on the
 * left. Phones show previous / next and "Page x of y" only. Buttons are 36px for a mouse and 44px
 * on touch screens.
 */
export function Pagination({
  info,
  onPage,
  disabled = false,
  label = "Pages",
  className,
}: {
  info: PageInfo;
  /** Called with the 0-based page to show. */
  onPage: (page: number) => void;
  /** While a page loads. */
  disabled?: boolean;
  label?: string;
  className?: string;
}) {
  const { page, totalPages } = info;
  const items = paginationRange(page, totalPages);
  const button =
    "grid h-9 min-w-9 place-items-center rounded-lg border px-2 text-[13px] font-semibold tabular-nums transition-colors focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 disabled:cursor-not-allowed disabled:opacity-50 pointer-coarse:h-11 pointer-coarse:min-w-11";
  const idle = "border-line bg-white text-muted hover:bg-brand-subtle hover:text-brand";

  return (
    <div
      className={cn(
        "flex flex-col items-center gap-3 border-t border-[#edf2f7] px-4 py-3 text-[13px] text-muted sm:flex-row sm:justify-between",
        className,
      )}
    >
      <p aria-live="polite">Showing {rangeText(info)}</p>
      {totalPages > 1 && (
        <nav aria-label={label} className="flex items-center gap-1">
          <button
            type="button"
            className={cn(button, idle)}
            onClick={() => onPage(page - 1)}
            disabled={disabled || page <= 0}
            aria-label="Previous page"
          >
            <Icon name="chevronRight" size={16} className="rotate-180" />
          </button>
          <span className="px-2 tabular-nums sm:hidden">
            Page {page + 1} of {totalPages}
          </span>
          {items.map((item, i) =>
            item === "gap" ? (
              <span key={`gap-${i}`} aria-hidden className="hidden w-7 text-center sm:inline">
                …
              </span>
            ) : (
              <button
                key={item}
                type="button"
                className={cn(
                  button,
                  "hidden sm:grid",
                  item === page ? "border-brand bg-brand text-white" : idle,
                )}
                onClick={() => onPage(item)}
                disabled={disabled}
                aria-label={`Page ${item + 1}`}
                aria-current={item === page ? "page" : undefined}
              >
                {item + 1}
              </button>
            ),
          )}
          <button
            type="button"
            className={cn(button, idle)}
            onClick={() => onPage(page + 1)}
            disabled={disabled || page >= totalPages - 1}
            aria-label="Next page"
          >
            <Icon name="chevronRight" size={16} />
          </button>
        </nav>
      )}
    </div>
  );
}
