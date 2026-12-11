import { describe, expect, it } from "vitest";

import { formatRate, percentToRate, rateToPercent, validatePercent } from "./rates";

describe("rates", () => {
  it.each([
    ["18", 0.18],
    ["12.5", 0.125],
    ["18.25", 0.1825],
    ["10", 0.1],
    ["7.5", 0.075],
    ["0.01", 0.0001],
    ["33.33", 0.3333],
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

  it.each([
    [0.1, "10"],
    [0.075, "7.5"],
    [0.1825, "18.25"],
    ["0.1000", "10"],
    [0, "0"],
    [1, "100"],
    [0.0001, "0.01"],
    [0.3333, "33.33"],
  ])("shows the fraction %s as %s in a percentage field", (rate, text) => {
    expect(rateToPercent(rate)).toBe(text);
  });

  it.each(["10", "7.5", "18.25", "0.07", "0.29", "57.14", "99.99", "100", "0"])(
    "round-trips %s%% without float drift",
    (percent) => {
      expect(rateToPercent(percentToRate(percent))).toBe(String(Number(percent)));
    },
  );

  it("never shows float noise", () => {
    expect(formatRate(0.075)).toBe("7.5%");
    expect(formatRate(0.0029)).toBe("0.29%");
  });
});
