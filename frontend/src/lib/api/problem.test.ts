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
});
