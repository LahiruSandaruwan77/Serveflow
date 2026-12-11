import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeAll, describe, expect, it } from "vitest";

import { ShareLinkDialog, useShareLink, type SharedLink } from "./ShareLinkDialog";

const URL = "https://app.serveflow.lk/invitations/secret-token_123";

const link: SharedLink = {
  url: URL,
  expiresAt: "2026-12-15T10:00:00Z",
  title: "Invitation link",
  recipient: "kasun@foodhub.lk",
  summary: "Invitation created.",
};

// jsdom has no <dialog> modal API and no matchMedia (read by Dialog's motion; reduced motion here).
beforeAll(() => {
  window.matchMedia ??= ((query: string) => ({
    matches: query.includes("reduce"),
    media: query,
    onchange: null,
    addEventListener: () => {},
    removeEventListener: () => {},
    addListener: () => {},
    removeListener: () => {},
    dispatchEvent: () => false,
  })) as typeof window.matchMedia;
  HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) {
    this.setAttribute("open", "");
  };
  HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) {
    this.removeAttribute("open");
  };
});

function Harness() {
  const share = useShareLink();
  return (
    <>
      <button type="button" onClick={() => share.show(link)}>
        Show
      </button>
      <ShareLinkDialog link={share.link} open={share.open} onClose={share.close} />
    </>
  );
}

describe("ShareLinkDialog (FR-074, FR-075)", () => {
  it("shows the link once, with the expiry and the note", async () => {
    const user = userEvent.setup();
    render(<Harness />);
    await user.click(screen.getByRole("button", { name: "Show" }));

    expect(screen.getByDisplayValue(URL)).toBeInTheDocument();
    expect(screen.getByText(/This link is shown only now/)).toBeInTheDocument();
    expect(screen.getByText("Works until")).toBeInTheDocument();
  });

  it("forgets the link after it closes", async () => {
    const user = userEvent.setup();
    const { container } = render(<Harness />);
    await user.click(screen.getByRole("button", { name: "Show" }));
    await user.click(screen.getByRole("button", { name: "Done" }));

    await waitFor(() => expect(container.innerHTML).not.toContain("secret-token_123"), { timeout: 2000 });
    expect(screen.queryByDisplayValue(URL)).not.toBeInTheDocument();
  });

  it("selects the link for manual copying when the clipboard is unavailable", async () => {
    const user = userEvent.setup();
    Object.defineProperty(navigator, "clipboard", { value: undefined, configurable: true });
    render(<Harness />);
    await user.click(screen.getByRole("button", { name: "Show" }));
    await user.click(screen.getByRole("button", { name: "Copy link" }));

    expect(screen.getByText(/Copying isn't available/)).toBeInTheDocument();
    expect(screen.getByDisplayValue(URL)).toHaveFocus();
  });
});
