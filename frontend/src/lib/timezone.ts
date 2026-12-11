import { useSyncExternalStore } from "react";

import type { SelectOption } from "@/components/ui/Select";

/** The fallback when the device's zone is unknown (server render, old browsers). */
export const DEFAULT_TIME_ZONE = "Asia/Colombo";

let cached: SelectOption[] | null = null;

/** Every IANA zone the browser knows, with Asia/Colombo always present. Built once. */
export function timeZoneOptions(): SelectOption[] {
  if (cached) return cached;
  let zones: string[];
  try {
    zones = Intl.supportedValuesOf("timeZone");
  } catch {
    zones = [];
  }
  if (!zones.includes(DEFAULT_TIME_ZONE)) zones = [DEFAULT_TIME_ZONE, ...zones];
  cached = zones.map((zone) => ({ value: zone, label: zone.replaceAll("_", " ") }));
  return cached;
}

/** The device's IANA zone when it is one of `timeZoneOptions()`, else Asia/Colombo. */
export function deviceTimeZone(): string {
  try {
    const zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
    if (zone && timeZoneOptions().some((z) => z.value === zone)) return zone;
  } catch {
    // fall through to the default
  }
  return DEFAULT_TIME_ZONE;
}

const noSubscribe = () => () => {};

/**
 * The device's zone, read after hydration (Asia/Colombo during the server render), so a form can
 * pre-select it without a hydration mismatch.
 */
export function useDeviceTimeZone(): string {
  return useSyncExternalStore(noSubscribe, deviceTimeZone, () => DEFAULT_TIME_ZONE);
}

/**
 * A date and time for people, e.g. "14 Dec 2026, 3:30 pm", in `timeZone` (the viewer's own zone
 * when omitted). Used for link expiry times (FR-074, FR-075).
 */
export function formatDateTime(iso: string, timeZone?: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
    hour12: true,
    timeZone,
  }).format(new Date(iso));
}
