import { describe, expect, it } from "vitest";

import { formatRate, percentToRate, validatePercent } from "./rates";

describe("rates", () => {
  it.each([
    ["18", 0.18],
    ["12.5", 0.125],
    ["18.25", 0.1825],
    ["0", 0],
    ["100", 1],
    ["  7 ", 0.07],
    ["", null],
  ])("converts %s%% to %s", (input, rate) => {
    expect(percentToRate(input)).toBe(rate);
  });

  it.each(["abc", "1.234", "-5", "101", "1,5"])("rejects %s", (input) => {
    expect(validatePercent(input)).not.toBeNull();
  });

  it.each(["", "0", "10", "99.99", "100"])("accepts %s", (input) => {
    expect(validatePercent(input)).toBeNull();
  });

  it("formats fractions as percentages", () => {
    expect(formatRate(0.1825)).toBe("18.25%");
    expect(formatRate("0.1000")).toBe("10%");
    expect(formatRate(null)).toBe("0%");
  });
});
