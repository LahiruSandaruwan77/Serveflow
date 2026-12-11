/**
 * New-password rules shared by password change, reset and invitation forms (NFR-002, FR-071,
 * FR-074, FR-075). Same limits as the server: at least 8 characters (counted like Java's
 * `@Size`, in UTF-16 units) and at most 72 UTF-8 bytes, because BCrypt reads no further.
 */
export const PASSWORD_MIN_LENGTH = 8;
export const PASSWORD_MAX_BYTES = 72;

export const utf8Length = (value: string) => new TextEncoder().encode(value).length;

export type PasswordValues = {
  /** Only on the change form; when given, the new password must differ from it. */
  currentPassword?: string;
  newPassword: string;
  confirmPassword: string;
};

export type PasswordErrors = Partial<Record<keyof PasswordValues, string>>;

/** Client-side checks before sending; the server still validates every rule. */
export function validatePasswords(values: PasswordValues): PasswordErrors {
  const errors: PasswordErrors = {};
  const { currentPassword, newPassword, confirmPassword } = values;

  if (currentPassword !== undefined && !currentPassword) {
    errors.currentPassword = "Enter your current password.";
  }

  if (!newPassword) errors.newPassword = "Enter a new password.";
  else if (newPassword.length < PASSWORD_MIN_LENGTH) {
    errors.newPassword = `Use at least ${PASSWORD_MIN_LENGTH} characters.`;
  } else if (utf8Length(newPassword) > PASSWORD_MAX_BYTES) {
    // Sinhala, Tamil and emoji characters take 3–4 bytes each, so the limit is not a plain count.
    errors.newPassword = "This password is too long. Use a shorter one.";
  } else if (currentPassword && newPassword === currentPassword) {
    errors.newPassword = "Choose a password that's different from your current one.";
  }

  if (!confirmPassword) errors.confirmPassword = "Enter the new password again.";
  else if (newPassword && confirmPassword !== newPassword) {
    errors.confirmPassword = "The passwords don't match.";
  }

  return errors;
}
