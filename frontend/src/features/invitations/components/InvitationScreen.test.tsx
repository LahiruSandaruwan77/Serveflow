import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";

import type { AuthStatus } from "@/features/auth/AuthProvider";
import type { Me } from "@/features/auth/types";
import { ApiError } from "@/lib/api/client";

import { InvitationScreen } from "./InvitationScreen";

const TOKEN = "secret-token_123";

const auth = vi.hoisted(() => ({
  status: "anonymous" as AuthStatus,
  me: null as Me | null,
  logout: vi.fn(async () => {}),
  reloadMe: vi.fn(async () => {}),
}));
const router = vi.hoisted(() => ({ replace: vi.fn(), push: vi.fn() }));
const api = vi.hoisted(() => ({
  previewInvitation: vi.fn(),
  acceptAsNewAccount: vi.fn(),
  acceptAsSignedInUser: vi.fn(),
}));

vi.mock("@/features/auth/AuthProvider", () => ({ useAuth: () => auth }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("../api", () => api);

const preview = (accountExists: boolean) => ({
  tenantName: "FoodHub Group",
  email: "kasun@foodhub.lk",
  role: "CASHIER" as const,
  accountExists,
  expiresAt: "2026-12-14T10:00:00Z",
});

beforeEach(() => {
  auth.status = "anonymous";
  auth.me = null;
});

describe("InvitationScreen (FR-074, UC-10)", () => {
  it("shows a skeleton, not a step, while the session is restored", async () => {
    auth.status = "loading";
    api.previewInvitation.mockResolvedValue(preview(false));
    render(<InvitationScreen token={TOKEN} />);

    // Give the preview time to arrive: the skeleton must stay while auth is loading.
    await vi.waitFor(() => expect(api.previewInvitation).toHaveBeenCalledWith(TOKEN));
    await Promise.resolve();
    expect(screen.getByRole("status", { name: "Loading the invitation" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /create account/i })).not.toBeInTheDocument();
  });

  it("sends an existing account to log in and come back", async () => {
    api.previewInvitation.mockResolvedValue(preview(true));
    render(<InvitationScreen token={TOKEN} />);

    const link = await screen.findByRole("link", { name: "Log in to join" });
    expect(link).toHaveAttribute("href", `/login?next=${encodeURIComponent(`/invitations/${TOKEN}`)}`);
    expect(screen.getByText(/invited you as Cashier/)).toBeInTheDocument();
  });

  it("switches to log in when the account appeared after the preview", async () => {
    api.previewInvitation.mockResolvedValue(preview(false));
    api.acceptAsNewAccount.mockRejectedValue(
      new ApiError({ status: 409, code: "ACCOUNT_EXISTS_LOGIN_REQUIRED", detail: "raw" }),
    );
    const user = userEvent.setup();
    render(<InvitationScreen token={TOKEN} />);

    await user.type(await screen.findByLabelText(/Full name/), "Kasun Perera");
    await user.type(screen.getByLabelText(/^Password/), "correct horse");
    await user.type(screen.getByLabelText(/^Confirm password/), "correct horse");
    await user.click(screen.getByRole("button", { name: "Create account and join" }));

    expect(api.acceptAsNewAccount).toHaveBeenCalledWith(TOKEN, {
      fullName: "Kasun Perera",
      password: "correct horse",
      phone: null,
    });
    expect(await screen.findByRole("link", { name: "Log in to join" })).toBeInTheDocument();
    expect(router.replace).not.toHaveBeenCalled();
  });

  it("explains an expired invitation without showing the token", async () => {
    api.previewInvitation.mockRejectedValue(new ApiError({ status: 410, code: "INVITATION_EXPIRED" }));
    const { container } = render(<InvitationScreen token={TOKEN} />);

    expect(await screen.findByRole("heading", { name: "This invitation has expired" })).toBeInTheDocument();
    expect(container.textContent).not.toContain(TOKEN);
  });
});
