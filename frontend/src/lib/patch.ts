/*
 * PATCH bodies send only what changed (SRS 5.2 "PATCH semantics"): an absent field is unchanged,
 * and an explicit `null` clears a field that may be empty (and is refused for the others). Forms
 * keep their own string state; the caller turns it into API values first (trimmed, `null` for an
 * emptied optional field, fractions for rates), then diffs those against the loaded values.
 */

type Comparable = string | number | boolean | null | readonly (string | number)[];

const same = (a: Comparable | undefined, b: Comparable | undefined): boolean => {
  if (Array.isArray(a) && Array.isArray(b)) {
    // Order-insensitive: id lists (e.g. branch ids) are sets.
    if (a.length !== b.length) return false;
    const sortedA = [...a].map(String).sort();
    const sortedB = [...b].map(String).sort();
    return sortedA.every((value, i) => value === sortedB[i]);
  }
  return Object.is(a, b);
};

/**
 * The fields of `next` whose value differs from `loaded`. Unchanged fields are left out, so an
 * untouched form produces `{}` (send nothing). A field set to `null` stays in as `null` (clear it).
 */
export function diffPatch<T extends Record<string, Comparable>>(loaded: T, next: T): Partial<T> {
  const patch: Partial<T> = {};
  for (const key of Object.keys(next) as (keyof T)[]) {
    if (!same(loaded[key], next[key])) patch[key] = next[key];
  }
  return patch;
}

export const isEmptyPatch = (patch: object) => Object.keys(patch).length === 0;

/** Only the listed keys of `values`, in that order. */
export function pick<T extends object, K extends keyof T>(values: T, keys: readonly K[]): Pick<T, K> {
  const result = {} as Pick<T, K>;
  for (const key of keys) result[key] = values[key];
  return result;
}

/** A trimmed text value, or `null` when it is blank (for fields the API lets you clear). */
export const blankToNull = (value: string): string | null => {
  const trimmed = value.trim();
  return trimmed ? trimmed : null;
};
