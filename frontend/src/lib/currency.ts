import type { SelectOption } from "@/components/ui/Select";

/*
 * Currency choices for the business settings (FR-072, BR-017). Every ISO 4217 code the browser
 * knows, labelled "LKR — Sri Lankan Rupee", with LKR first. Browsers without
 * `Intl.supportedValuesOf` get a short list. The current value is always offered, so a saved code
 * never disappears from its own field.
 */

const FALLBACK = ["LKR", "USD", "EUR", "GBP", "INR", "AUD"];
const PREFERRED = "LKR";

function supportedCodes(): string[] {
  try {
    const codes = Intl.supportedValuesOf("currency");
    return codes.length ? codes : FALLBACK;
  } catch {
    return FALLBACK;
  }
}

function currencyName(code: string): string | undefined {
  try {
    return new Intl.DisplayNames(["en"], { type: "currency" }).of(code);
  } catch {
    return undefined;
  }
}

export function currencyOptions(current?: string, codes: string[] = supportedCodes()): SelectOption[] {
  const all = new Set(codes.map((c) => c.toUpperCase()));
  if (current) all.add(current.toUpperCase());
  const ordered = [...all].sort((a, b) => (a === PREFERRED ? -1 : b === PREFERRED ? 1 : a.localeCompare(b)));
  return ordered.map((code) => {
    const name = currencyName(code);
    return { value: code, label: name && name !== code ? `${code} — ${name}` : code };
  });
}
