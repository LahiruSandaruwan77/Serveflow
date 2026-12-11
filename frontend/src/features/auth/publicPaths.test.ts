import { describe, expect, it } from "vitest";

import { isPublicAuthPath } from "./publicPaths";

describe("isPublicAuthPath", () => {
  it.each(["/login", "/register", "/register/", "/invitations/abc_DEF-123", "/reset-password/abc_DEF-123"])(
    "treats %s as public",
    (path) => {
      expect(isPublicAuthPath(path)).toBe(true);
    },
  );

  it.each([
    "/",
    "/t/abc",
    "/t/abc/branches",
    "/account/password",
    "/admin",
    "/invitations",
    "/invitations/",
    "/reset-password",
    "/loginx",
    "/t/abc/invitations/xyz",
  ])("treats %s as protected", (path) => {
    expect(isPublicAuthPath(path)).toBe(false);
  });
});
