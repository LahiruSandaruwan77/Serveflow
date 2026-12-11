import { describe, expect, it } from "vitest";

import { currencyOptions } from "./currency";

describe("currencyOptions (FR-072)", () => {
  it("puts LKR first and names each currency", () => {
    const options = currencyOptions();
    expect(options[0].value).toBe("LKR");
    expect(options[0].label).toMatch(/^LKR — /);
    expect(options.some((o) => o.value === "USD")).toBe(true);
  });

  it("keeps the saved currency even when the list lacks it", () => {
    const options = currencyOptions("XTS", ["USD", "LKR"]);
    expect(options.map((o) => o.value)).toEqual(["LKR", "USD", "XTS"]);
  });

  it("lists each code once", () => {
    const values = currencyOptions("lkr", ["LKR", "USD"]).map((o) => o.value);
    expect(values).toEqual(["LKR", "USD"]);
  });
});
