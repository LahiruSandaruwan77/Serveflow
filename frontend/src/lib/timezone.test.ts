import { afterEach, describe, expect, it, vi } from "vitest";

import { DEFAULT_TIME_ZONE, deviceTimeZone, timeZoneOptions } from "./timezone";

describe("time zones", () => {
  afterEach(() => vi.restoreAllMocks());

  it("always offers Asia/Colombo, with readable labels", () => {
    const options = timeZoneOptions();
    expect(options.some((o) => o.value === DEFAULT_TIME_ZONE)).toBe(true);
    expect(options.every((o) => !o.label.includes("_"))).toBe(true);
  });

  it("picks the device's zone when the list has it", () => {
    vi.spyOn(Intl.DateTimeFormat.prototype, "resolvedOptions").mockReturnValue({
      timeZone: "Europe/London",
    } as Intl.ResolvedDateTimeFormatOptions);
    expect(deviceTimeZone()).toBe("Europe/London");
  });

  it("falls back to Asia/Colombo for an unknown zone", () => {
    vi.spyOn(Intl.DateTimeFormat.prototype, "resolvedOptions").mockReturnValue({
      timeZone: "Mars/Olympus",
    } as Intl.ResolvedDateTimeFormatOptions);
    expect(deviceTimeZone()).toBe(DEFAULT_TIME_ZONE);
  });
});
