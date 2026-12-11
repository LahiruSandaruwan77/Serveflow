/*
 * The API stores service charge and tax as fractions with up to 4 decimals (0.1825 = 18.25%).
 * Forms take percentages with up to 2 decimals. String arithmetic avoids float noise.
 */

const PERCENT = /^\d{1,3}(\.\d{1,2})?$/;

/** An error message for a percentage field, or null when valid. Blank is valid (means 0%). */
export function validatePercent(input: string): string | null {
  const value = input.trim();
  if (!value) return null;
  if (!PERCENT.test(value)) return "Enter a number like 10 or 12.5, with up to 2 decimals.";
  if (Number(value) > 100) return "Enter a value between 0 and 100.";
  return null;
}

/** "18" → 0.18, "12.5" → 0.125, "" → null. Assumes validatePercent passed. */
export function percentToRate(input: string): number | null {
  const value = input.trim();
  if (!value) return null;
  const [whole, fraction = ""] = value.split(".");
  const hundredths = Number(whole) * 100 + Number(fraction.padEnd(2, "0"));
  return Number((hundredths / 10000).toFixed(4));
}

/**
 * A fraction from the API as the text a percentage field shows: 0.1825 → "18.25", 0.1 → "10",
 * 0.075 → "7.5", 0 → "0". Rounds to 2 decimals first, so float noise (0.075 × 100 is
 * 7.499999…) never reaches the form.
 */
export function rateToPercent(rate: number | string | null | undefined): string {
  const n = Number(rate ?? 0);
  if (!Number.isFinite(n)) return "";
  return String(Number((n * 100).toFixed(2)));
}

/** 0.1825 → "18.25%", 0.1 → "10%". */
export function formatRate(rate: number | string | null | undefined): string {
  const n = Number(rate ?? 0);
  if (!Number.isFinite(n)) return "—";
  return `${Number((n * 100).toFixed(2))}%`;
}
