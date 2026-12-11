/*
 * Paging for list endpoints (SRS 5.2): `page` is 0-based; the response has `page`, `size`,
 * `totalElements` and `totalPages`. Pure, so the range and the summary text are tested.
 */

export const PAGE_SIZE = 20;

export type PageInfo = { page: number; size: number; totalElements: number; totalPages: number };

/** A 0-based page index to show as a button, or a gap ("…"). */
export type PageItem = number | "gap";

/**
 * The page buttons to show: always the first and last page, the current page with `siblings` on
 * each side, and a gap where pages are skipped. A gap that would hide a single page shows that
 * page instead. Seven or fewer pages show all of them.
 */
export function paginationRange(page: number, totalPages: number, siblings = 1): PageItem[] {
  if (totalPages <= 0) return [];
  const last = totalPages - 1;
  const current = Math.min(Math.max(page, 0), last);
  if (totalPages <= 5 + 2 * siblings) return Array.from({ length: totalPages }, (_, i) => i);

  let start = Math.max(1, current - siblings);
  let end = Math.min(last - 1, current + siblings);
  // Keep the same number of buttons near either end.
  const span = 2 * siblings + 2;
  if (current - siblings <= 2) {
    start = 1;
    end = Math.min(last - 1, span);
  } else if (current + siblings >= last - 2) {
    start = Math.max(1, last - span);
    end = last - 1;
  }

  const items: PageItem[] = [0];
  if (start > 1) items.push("gap");
  for (let i = start; i <= end; i++) items.push(i);
  if (end < last - 1) items.push("gap");
  items.push(last);
  return items;
}

/** "21 to 40 of 42", or "No results" for an empty list. */
export function rangeText({ page, size, totalElements }: Pick<PageInfo, "page" | "size" | "totalElements">): string {
  if (totalElements <= 0) return "No results";
  const from = Math.min(page * size + 1, totalElements);
  const to = Math.min((page + 1) * size, totalElements);
  const n = new Intl.NumberFormat("en-LK");
  return `${n.format(from)} to ${n.format(to)} of ${n.format(totalElements)}`;
}
