import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

type Client = typeof import("./client");

const BASE = "http://localhost:8080/api/v1";

const json = (status: number, body: unknown, headers: Record<string, string> = {}) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json", ...headers },
  });

const unauthorized = () => json(401, { status: 401, code: "UNAUTHORIZED" });

/** fetch mock: protected calls succeed only with the given bearer token; refresh is scripted. */
function mockServer(validToken: string, refresh: () => Promise<Response>) {
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    if (url === `${BASE}/auth/refresh`) return refresh();
    if (url === `${BASE}/auth/login`) return json(401, { status: 401, code: "INVALID_CREDENTIALS" });
    const auth = new Headers(init?.headers).get("Authorization");
    return auth === `Bearer ${validToken}` ? json(200, { url }) : unauthorized();
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

const refreshCalls = (fetchMock: ReturnType<typeof vi.fn>) =>
  fetchMock.mock.calls.filter(([url]) => String(url) === `${BASE}/auth/refresh`).length;

let client: Client;

beforeEach(async () => {
  vi.resetModules();
  client = await import("./client");
  client.setAccessToken("expired-token");
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("api client refresh (ADR-03, FR-069)", () => {
  it("shares one refresh between concurrent 401s and retries each request", async () => {
    let release!: () => void;
    const gate = new Promise<void>((resolve) => (release = resolve));
    const fetchMock = mockServer("fresh-token", async () => {
      await gate;
      return json(200, { accessToken: "fresh-token", tokenType: "Bearer", expiresIn: 900 });
    });

    const requests = Promise.all([
      client.api<{ url: string }>("/me"),
      client.api<{ url: string }>("/tenants/t1/branches"),
      client.api<{ url: string }>("/tenants/t1/restaurants"),
    ]);
    // Let all three requests receive their 401 before the refresh answers.
    await vi.waitFor(() => expect(refreshCalls(fetchMock)).toBe(1));
    release();

    const results = await requests;
    expect(results.map((r) => r.url)).toEqual([
      `${BASE}/me`,
      `${BASE}/tenants/t1/branches`,
      `${BASE}/tenants/t1/restaurants`,
    ]);
    expect(refreshCalls(fetchMock)).toBe(1);
    expect(client.getAccessToken()).toBe("fresh-token");
  });

  it("retries the original request with the new token", async () => {
    const fetchMock = mockServer("fresh-token", async () =>
      json(200, { accessToken: "fresh-token", tokenType: "Bearer", expiresIn: 900 }),
    );

    await expect(client.api("/me")).resolves.toEqual({ url: `${BASE}/me` });

    const lastCall = fetchMock.mock.calls.at(-1)!;
    expect(String(lastCall[0])).toBe(`${BASE}/me`);
    expect(new Headers(lastCall[1]?.headers).get("Authorization")).toBe("Bearer fresh-token");
  });

  it("runs the session-expired handler and throws when refresh is rejected", async () => {
    mockServer("fresh-token", async () =>
      json(401, { status: 401, code: "INVALID_REFRESH_TOKEN" }),
    );
    const expired = vi.fn();
    client.onSessionExpired(expired);

    await expect(client.api("/me")).rejects.toMatchObject({ status: 401, code: "UNAUTHORIZED" });
    expect(expired).toHaveBeenCalledTimes(1);
    expect(client.getAccessToken()).toBeNull();
  });

  it("does not refresh on a 401 from an /auth endpoint", async () => {
    const fetchMock = mockServer("fresh-token", async () =>
      json(200, { accessToken: "fresh-token", tokenType: "Bearer", expiresIn: 900 }),
    );
    const expired = vi.fn();
    client.onSessionExpired(expired);

    await expect(
      client.api("/auth/login", { method: "POST", body: { email: "a@b.lk", password: "x" } }),
    ).rejects.toMatchObject({ code: "INVALID_CREDENTIALS" });
    expect(refreshCalls(fetchMock)).toBe(0);
    expect(expired).not.toHaveBeenCalled();
  });

  it("serialises refreshes across tabs with a Web Lock", async () => {
    const request = vi.fn((_name: string, callback: () => Promise<unknown>) => callback());
    vi.stubGlobal("navigator", { locks: { request } });
    mockServer("fresh-token", async () =>
      json(200, { accessToken: "fresh-token", tokenType: "Bearer", expiresIn: 900 }),
    );

    await client.api("/me");
    expect(request).toHaveBeenCalledWith("sf-refresh", expect.any(Function));
  });

  it("keeps the session when refresh fails for an unexpected reason", async () => {
    mockServer("fresh-token", async () => json(503, { status: 503, code: "INTERNAL_ERROR" }));
    const expired = vi.fn();
    client.onSessionExpired(expired);

    await expect(client.api("/me")).rejects.toMatchObject({ status: 503 });
    expect(expired).not.toHaveBeenCalled();
  });

  it("sends no Authorization header for an anonymous call, even with a session", async () => {
    client.setAccessToken("fresh-token");
    const fetchMock = mockServer("fresh-token", async () =>
      json(200, { accessToken: "fresh-token", tokenType: "Bearer", expiresIn: 900 }),
    );

    await client.api("/invitations/abc", { anonymous: true }).catch(() => undefined);

    const [, init] = fetchMock.mock.calls[0];
    expect(new Headers(init?.headers).has("Authorization")).toBe(false);
  });

  it("returns a 401 from an anonymous call as an error, without refresh or logout", async () => {
    const fetchMock = mockServer("fresh-token", async () =>
      json(200, { accessToken: "fresh-token", tokenType: "Bearer", expiresIn: 900 }),
    );
    const expired = vi.fn();
    client.onSessionExpired(expired);

    await expect(
      client.api("/invitations/abc/accept", { method: "POST", body: {}, anonymous: true }),
    ).rejects.toMatchObject({ status: 401, code: "UNAUTHORIZED" });
    expect(refreshCalls(fetchMock)).toBe(0);
    expect(expired).not.toHaveBeenCalled();
    // The session of whoever is logged in on this browser is left alone.
    expect(client.getAccessToken()).toBe("expired-token");
  });

  it("reads Retry-After from a problem response", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn(async () =>
        json(429, { status: 429, code: "TOO_MANY_ATTEMPTS" }, { "Retry-After": "840" }),
      ),
    );
    await expect(
      client.api("/auth/login", { method: "POST", body: {} }),
    ).rejects.toMatchObject({ code: "TOO_MANY_ATTEMPTS", retryAfter: 840 });
  });
});
