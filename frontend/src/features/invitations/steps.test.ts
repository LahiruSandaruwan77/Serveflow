import { describe, expect, it } from "vitest";

import type { Me } from "@/features/auth/types";

import { chooseInvitationStep, invitationAuth, invitationProblem, type InvitationAuth } from "./steps";

const invited = "Kasun@FoodHub.lk";
const preview = (accountExists: boolean) => ({ email: invited, accountExists });

const me = (email: string): Me => ({
  id: "u1",
  email,
  fullName: "Someone",
  platformRole: "NONE",
  mustChangePassword: false,
  memberships: [],
});

const loading: InvitationAuth = { kind: "loading" };
const anonymous: InvitationAuth = { kind: "anonymous" };
const signedIn = (email: string): InvitationAuth => ({ kind: "signed-in", email });

describe("invitationAuth", () => {
  it("keeps loading while the session is restored", () => {
    expect(invitationAuth("loading", null)).toEqual(loading);
  });

  it("uses the signed-in user's email", () => {
    expect(invitationAuth("authenticated", me("a@b.lk"))).toEqual(signedIn("a@b.lk"));
  });

  it.each(["anonymous", "signed-out", "unavailable"] as const)("treats %s as a visitor", (status) => {
    expect(invitationAuth(status, null)).toEqual(anonymous);
  });
});

describe("chooseInvitationStep (FR-074, UC-10)", () => {
  it.each([true, false])("shows a skeleton while the session loads (accountExists %s)", (exists) => {
    expect(chooseInvitationStep(preview(exists), loading)).toBe("loading");
  });

  it("asks a visitor with no account to create one", () => {
    expect(chooseInvitationStep(preview(false), anonymous)).toBe("create-account");
  });

  it("asks a visitor whose email has an account to log in", () => {
    expect(chooseInvitationStep(preview(true), anonymous)).toBe("log-in-to-join");
  });

  it("switches to log in after ACCOUNT_EXISTS_LOGIN_REQUIRED", () => {
    expect(chooseInvitationStep(preview(false), anonymous, true)).toBe("log-in-to-join");
  });

  it.each(["Kasun@FoodHub.lk", "kasun@foodhub.lk", "KASUN@FOODHUB.LK", " kasun@foodhub.lk "])(
    "lets the invited user (%s) join, ignoring case",
    (email) => {
      expect(chooseInvitationStep(preview(true), signedIn(email))).toBe("join");
      // Even if the preview was loaded before the account existed.
      expect(chooseInvitationStep(preview(false), signedIn(email))).toBe("join");
    },
  );

  it.each([true, false])("asks someone signed in as another user to log out (accountExists %s)", (exists) => {
    expect(chooseInvitationStep(preview(exists), signedIn("nimal@foodhub.lk"))).toBe("wrong-account");
    expect(chooseInvitationStep(preview(exists), signedIn("kasun@foodhub.lk.evil"))).toBe("wrong-account");
  });
});

describe("invitationProblem", () => {
  it.each([
    "INVITATION_NOT_FOUND",
    "INVITATION_NOT_ACTIVE",
    "INVITATION_EXPIRED",
    "INVITATION_EMAIL_MISMATCH",
    "ALREADY_A_MEMBER",
    "BRANCH_NO_LONGER_ACTIVE",
    "TENANT_SUSPENDED",
    "ACCOUNT_INACTIVE",
  ])("ends the flow with an explanation for %s", (code) => {
    expect(invitationProblem(code)).not.toBeNull();
  });

  it("offers the dashboard to an existing member and log out on a mismatch", () => {
    expect(invitationProblem("ALREADY_A_MEMBER")?.action).toBe("dashboard");
    expect(invitationProblem("INVITATION_EMAIL_MISMATCH")?.action).toBe("log-out");
  });

  it.each([undefined, "ACCOUNT_EXISTS_LOGIN_REQUIRED", "VALIDATION_FAILED", "INTERNAL_ERROR", "toString"])(
    "keeps the form for %s",
    (code) => {
      expect(invitationProblem(code)).toBeNull();
    },
  );
});
