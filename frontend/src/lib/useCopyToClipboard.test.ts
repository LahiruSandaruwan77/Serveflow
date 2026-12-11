import { describe, expect, it, vi } from "vitest";

import { copyText } from "./useCopyToClipboard";

describe("copyText", () => {
  it("writes the text and reports success", async () => {
    const writeText = vi.fn(async () => {});
    await expect(copyText("https://app.serveflow.lk/invitations/x", { writeText })).resolves.toBe(true);
    expect(writeText).toHaveBeenCalledWith("https://app.serveflow.lk/invitations/x");
  });

  it("reports failure when the browser refuses", async () => {
    const writeText = vi.fn(async () => {
      throw new DOMException("Denied", "NotAllowedError");
    });
    await expect(copyText("x", { writeText })).resolves.toBe(false);
  });

  it("reports failure when there is no Clipboard API", async () => {
    await expect(copyText("x", undefined)).resolves.toBe(false);
  });
});
