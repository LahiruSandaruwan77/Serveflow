import { afterEach, describe, expect, it, vi } from "vitest";

import { DEFAULT_TIME_ZONE, deviceTimeZone, formatDateTime, timeZoneOptions } from "./timezone";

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

describe("formatDateTime", () => {
  it("shows the instant in the given zone", () => {
    // 10:00 UTC is 15:30 in Colombo (UTC+5:30) and 10:00 in London in December.
    expect(formatDateTime("2026-12-14T10:00:00Z", "Asia/Colombo")).toMatch(/^14 Dec 2026, 3:30\spm$/i);
    expect(formatDateTime("2026-12-14T10:00:00Z", "Europe/London")).toMatch(/^14 Dec 2026, 10:00\sam$/i);
  });

  it("moves to the next day when the zone does", () => {
    expect(formatDateTime("2026-12-14T20:00:00Z", "Asia/Colombo")).toMatch(/^15 Dec 2026, 1:30\sam$/i);
  });
});
