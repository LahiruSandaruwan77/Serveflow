import { describe, expect, it } from "vitest";

import { paginationRange, rangeText } from "./pagination";

describe("paginationRange (SRS 5.2 paging)", () => {
  it("shows nothing without pages", () => {
    expect(paginationRange(0, 0)).toEqual([]);
  });

  it("shows every page when there are few", () => {
    expect(paginationRange(0, 1)).toEqual([0]);
    expect(paginationRange(3, 7)).toEqual([0, 1, 2, 3, 4, 5, 6]);
  });

  it("collapses the far end near the start", () => {
    expect(paginationRange(0, 12)).toEqual([0, 1, 2, 3, 4, "gap", 11]);
    expect(paginationRange(2, 12)).toEqual([0, 1, 2, 3, 4, "gap", 11]);
  });

  it("collapses both sides in the middle", () => {
    expect(paginationRange(5, 12)).toEqual([0, "gap", 4, 5, 6, "gap", 11]);
  });

  it("collapses the near end at the end", () => {
    expect(paginationRange(11, 12)).toEqual([0, "gap", 7, 8, 9, 10, 11]);
    expect(paginationRange(9, 12)).toEqual([0, "gap", 7, 8, 9, 10, 11]);
  });

  it("always includes the first, last and current page, and never two gaps in a row", () => {
    for (let total = 1; total <= 30; total++) {
      for (let page = 0; page < total; page++) {
        const items = paginationRange(page, total);
        expect(items).toContain(0);
        expect(items).toContain(total - 1);
        expect(items).toContain(page);
        expect(items.length).toBeLessThanOrEqual(7);
        items.forEach((item, i) => {
          if (item === "gap") expect(items[i + 1]).not.toBe("gap");
        });
        const numbers = items.filter((i): i is number => i !== "gap");
        expect(numbers).toEqual([...numbers].sort((a, b) => a - b));
      }
    }
  });

  it("clamps a page beyond the end", () => {
    expect(paginationRange(40, 3)).toEqual([0, 1, 2]);
  });
});

describe("rangeText", () => {
  it("describes the visible rows", () => {
    expect(rangeText({ page: 0, size: 20, totalElements: 42 })).toBe("1 to 20 of 42");
    expect(rangeText({ page: 2, size: 20, totalElements: 42 })).toBe("41 to 42 of 42");
    expect(rangeText({ page: 0, size: 20, totalElements: 1 })).toBe("1 to 1 of 1");
  });

  it("groups thousands", () => {
    expect(rangeText({ page: 60, size: 20, totalElements: 1234 })).toBe("1,201 to 1,220 of 1,234");
  });

  it("says there are no results for an empty list", () => {
    expect(rangeText({ page: 0, size: 20, totalElements: 0 })).toBe("No results");
  });
});
