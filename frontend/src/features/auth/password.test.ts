import { describe, expect, it } from "vitest";

import { utf8Length, validatePasswords } from "./password";

describe("validatePasswords (NFR-002, FR-071, FR-075)", () => {
  const ok = { newPassword: "correct horse", confirmPassword: "correct horse" };

  it("accepts a valid new password", () => {
    expect(validatePasswords(ok)).toEqual({});
    expect(validatePasswords({ ...ok, currentPassword: "old-password" })).toEqual({});
  });

  it("asks for each field when empty", () => {
    expect(validatePasswords({ currentPassword: "", newPassword: "", confirmPassword: "" })).toEqual({
      currentPassword: "Enter your current password.",
      newPassword: "Enter a new password.",
      confirmPassword: "Enter the new password again.",
    });
  });

  it("does not ask for the current password on reset and invitation forms", () => {
    expect(validatePasswords({ newPassword: "", confirmPassword: "" })).not.toHaveProperty("currentPassword");
  });

  it("needs at least 8 characters", () => {
    expect(validatePasswords({ newPassword: "1234567", confirmPassword: "1234567" }).newPassword).toMatch(
      /at least 8/,
    );
    expect(validatePasswords({ newPassword: "12345678", confirmPassword: "12345678" })).toEqual({});
  });

  it("allows exactly 72 UTF-8 bytes and refuses 73", () => {
    const at = "a".repeat(72);
    const over = "a".repeat(73);
    expect(validatePasswords({ newPassword: at, confirmPassword: at })).toEqual({});
    expect(validatePasswords({ newPassword: over, confirmPassword: over }).newPassword).toMatch(/too long/);
  });

  it("counts multi-byte characters as bytes, not characters", () => {
    // 24 Sinhala letters: 24 characters, 72 bytes (allowed). One more: 75 bytes (refused).
    const sinhala = "අ".repeat(24);
    expect(utf8Length(sinhala)).toBe(72);
    expect(validatePasswords({ newPassword: sinhala, confirmPassword: sinhala })).toEqual({});
    const longer = sinhala + "අ";
    expect(validatePasswords({ newPassword: longer, confirmPassword: longer }).newPassword).toMatch(/too long/);
    // 18 emoji: 36 UTF-16 units, 72 bytes.
    const emoji = "🍛".repeat(18);
    expect(utf8Length(emoji)).toBe(72);
    expect(validatePasswords({ newPassword: emoji, confirmPassword: emoji })).toEqual({});
    const moreEmoji = emoji + "🍛";
    expect(validatePasswords({ newPassword: moreEmoji, confirmPassword: moreEmoji }).newPassword).toMatch(
      /too long/,
    );
  });

  it("needs the confirmation to match", () => {
    expect(validatePasswords({ newPassword: "correct horse", confirmPassword: "correct horsE" })).toEqual({
      confirmPassword: "The passwords don't match.",
    });
  });

  it("refuses a new password equal to the current one", () => {
    expect(
      validatePasswords({ currentPassword: "same-password", newPassword: "same-password", confirmPassword: "same-password" }),
    ).toEqual({ newPassword: "Choose a password that's different from your current one." });
  });
});
