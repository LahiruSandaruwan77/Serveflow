import { describe, expect, it } from "vitest";

import { ApiError } from "./client";
import { errorMessage, fieldErrors, tooManyAttemptsMessage } from "./problem";

describe("problem helpers (ADR-13, NFR-021)", () => {
  it("maps field paths and capitalises messages", () => {
    const error = new ApiError({
      status: 400,
      code: "VALIDATION_FAILED",
      errors: { "owner.email": "must be a well-formed email address", "branch.code": "invalid" },
    });
    expect(fieldErrors(error, (path) => path.split(".")[1])).toEqual({
      email: "Must be a well-formed email address",
      code: "Invalid",
    });
  });

  it("returns no field errors for other failures", () => {
    expect(fieldErrors(new TypeError("Failed to fetch"))).toEqual({});
  });

  it("chooses the message by code, falling back to detail", () => {
    expect(errorMessage(new ApiError({ status: 409, code: "EMAIL_TAKEN" }))).toMatch(/already exists/);
    expect(errorMessage(new ApiError({ status: 418, code: "TEAPOT", detail: "Short and stout" }))).toBe(
      "Short and stout",
    );
    expect(errorMessage(new TypeError("Failed to fetch"))).toMatch(/Can't reach Serveflow/);
  });

  it("rounds the Retry-After wait up to minutes", () => {
    expect(tooManyAttemptsMessage(840)).toBe("Too many sign-in attempts. Try again in 14 minutes.");
    expect(tooManyAttemptsMessage(30)).toBe("Too many sign-in attempts. Try again in about a minute.");
    expect(tooManyAttemptsMessage(undefined)).toMatch(/few minutes/);
  });

  it("words the rate limit for where it is shown", () => {
    const limited = new ApiError({ status: 429, code: "TOO_MANY_ATTEMPTS" }, 840);
    expect(errorMessage(limited)).toBe("Too many sign-in attempts. Try again in 14 minutes.");
    expect(errorMessage(limited, "password-change")).toBe("Too many wrong passwords. Try again in 14 minutes.");
    expect(tooManyAttemptsMessage(undefined, "password-change")).toBe(
      "Too many wrong passwords. Wait a few minutes, then try again.",
    );
  });

  it("uses a context message where one exists, the default otherwise", () => {
    const member = new ApiError({ status: 409, code: "ALREADY_A_MEMBER", detail: "raw detail" });
    expect(errorMessage(member, "invitation-accept")).toMatch(/You're already a member/);
    expect(errorMessage(member)).toMatch(/already an active member/);
  });

  it.each([
    "CURRENT_PASSWORD_INCORRECT",
    "PASSWORD_UNCHANGED",
    "PASSWORD_CHANGE_REQUIRED",
    "RESET_LINK_INVALID",
    "INVITATION_NOT_FOUND",
    "INVITATION_NOT_ACTIVE",
    "INVITATION_EXPIRED",
    "INVITATION_EMAIL_MISMATCH",
    "ACCOUNT_EXISTS_LOGIN_REQUIRED",
    "ALREADY_A_MEMBER",
    "BRANCH_NO_LONGER_ACTIVE",
    "RESTAURANT_FORBIDDEN",
    "CURRENCY_LOCKED",
    "RESTAURANT_HAS_ACTIVE_BRANCHES",
    "BRANCH_HAS_OPEN_ORDERS",
    "BRANCH_FIELD_FORBIDDEN",
    "LAST_OWNER",
    "CANNOT_MODIFY_SELF",
    "MEMBER_OUT_OF_SCOPE",
    "ROLE_NOT_ALLOWED",
    "BRANCH_ASSIGNMENT_REQUIRED",
    "USER_ACCOUNT_INACTIVE",
    "MEMBER_NOT_FOUND",
    "MEMBER_NOT_ACTIVE",
    "USER_IN_MULTIPLE_TENANTS",
    "INVITATION_PENDING",
    "INVITATION_NOT_PENDING",
    "INVITATION_OUT_OF_SCOPE",
  ])("has its own message for %s, never the raw detail", (code) => {
    const message = errorMessage(new ApiError({ status: 400, code, detail: "raw detail" }));
    expect(message).not.toBe("raw detail");
  });

  it("says the reset link is no longer valid in plain words", () => {
    expect(errorMessage(new ApiError({ status: 410, code: "RESET_LINK_INVALID" }))).toBe(
      "This link is no longer valid. Ask your manager for a new one.",
    );
  });

  it("words staff errors for the staff page", () => {
    const err = (code: string) => new ApiError({ status: 409, code });
    expect(errorMessage(err("ALREADY_A_MEMBER"), "staff")).toBe("This person is already on your team.");
    expect(errorMessage(err("BRANCH_NOT_FOUND"), "staff")).toMatch(/branch you chose/);
    expect(errorMessage(err("BRANCH_NOT_FOUND"))).toMatch(/doesn't exist/);
    expect(errorMessage(err("LAST_OWNER"), "staff")).toBe("A restaurant must keep at least one active owner.");
    expect(errorMessage(err("INVITATION_PENDING"), "staff")).toMatch(/Use Resend on the Invitations tab/);
  });
});
