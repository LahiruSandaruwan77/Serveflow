import { API_BASE_URL } from "@/lib/env";

/** RFC 9457 problem details returned by the API (ADR-13). Branch on `code`, never on `detail`. */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status: number;
  detail?: string;
  code?: string;
  correlationId?: string;
  /** Field path (e.g. `owner.email`) → message, for `VALIDATION_FAILED`. */
  errors?: Record<string, string>;
}

export class ApiError extends Error {
  /** Seconds from the `Retry-After` header, when the server sent one (e.g. `TOO_MANY_ATTEMPTS`). */
  readonly retryAfter?: number;

  constructor(
    public readonly problem: ProblemDetail,
    retryAfter?: number,
  ) {
    super(problem.detail ?? problem.title ?? `Request failed (${problem.status})`);
    this.name = "ApiError";
    this.retryAfter = retryAfter;
  }

  get status() {
    return this.problem.status;
  }

  get code() {
    return this.problem.code;
  }
}

/** Login and refresh response body. The refresh token itself is only in the HttpOnly cookie. */
export interface TokenResponse {
  accessToken: string;
  tokenType: "Bearer";
  expiresIn: number;
}

/*
 * Session state (ADR-03). The access token lives in module memory only: never localStorage,
 * sessionStorage or a JS-readable cookie. The refresh token is the HttpOnly `sf_refresh` cookie
 * that the browser sends to /api/v1/auth/* by itself.
 */
let accessToken: string | null = null;
let refreshInFlight: Promise<string | null> | null = null;
let sessionExpiredHandler: (() => void) | null = null;

export const setAccessToken = (token: string | null) => {
  accessToken = token;
};

export const getAccessToken = () => accessToken;

/**
 * Registers the callback run when the session cannot be renewed (refresh rejected). The auth
 * provider uses it to clear its state and send the user to `/login?next=…`. Returns an unsubscribe.
 */
export function onSessionExpired(handler: () => void): () => void {
  sessionExpiredHandler = handler;
  return () => {
    if (sessionExpiredHandler === handler) sessionExpiredHandler = null;
  };
}

const REFRESH_LOCK = "sf-refresh";

/** `/auth/*` calls never trigger a refresh: a 401 there is a real answer (bad password, bad cookie). */
const isAuthPath = (path: string) => path.startsWith("/auth/");

async function toApiError(response: Response): Promise<ApiError> {
  const problem: ProblemDetail = await response
    .json()
    .catch(() => ({ status: response.status, title: response.statusText }));
  const retryAfterHeader = response.headers.get("Retry-After");
  const retryAfter = retryAfterHeader ? Number.parseInt(retryAfterHeader, 10) : undefined;
  return new ApiError(
    { ...problem, status: response.status },
    Number.isFinite(retryAfter) ? retryAfter : undefined,
  );
}

async function postRefresh(): Promise<string | null> {
  const response = await fetch(`${API_BASE_URL}/api/v1/auth/refresh`, {
    method: "POST",
    credentials: "include",
    headers: { Accept: "application/json" },
  });
  if (response.ok) {
    const body = (await response.json()) as TokenResponse;
    accessToken = body.accessToken;
    return accessToken;
  }
  // 401 INVALID_REFRESH_TOKEN or 403 ACCOUNT_INACTIVE: the server has cleared the cookie.
  if (response.status === 401 || response.status === 403) {
    accessToken = null;
    return null;
  }
  throw await toApiError(response);
}

/**
 * Renews the access token from the refresh cookie. Single flight: concurrent callers in this tab
 * share one request, and a Web Lock serialises refreshes across tabs, because two refreshes with
 * the same cookie count as token reuse and revoke the whole family (ADR-03, FR-069).
 *
 * Resolves to the new token, or `null` when there is no valid session. Throws only for
 * unexpected failures (network error, 5xx), which do not end the session.
 */
export function refreshSession(): Promise<string | null> {
  if (!refreshInFlight) {
    const locks = typeof navigator !== "undefined" ? navigator.locks : undefined;
    // The lock is held until postRefresh settles; request() resolves with its result.
    const run = locks
      ? (locks.request(REFRESH_LOCK, postRefresh) as unknown as Promise<string | null>)
      : postRefresh();
    refreshInFlight = run.finally(() => {
      refreshInFlight = null;
    });
  }
  return refreshInFlight;
}

type RequestOptions = Omit<RequestInit, "body"> & {
  body?: unknown;
  idempotencyKey?: string;
  /**
   * Sends no `Authorization` header, never refreshes and never ends the session on a 401. For
   * public endpoints that would act on a token if one were sent, e.g. accepting an invitation as a
   * new account while someone else is logged in on this browser (FR-074).
   */
  anonymous?: boolean;
};

function send(path: string, options: RequestOptions, token: string | null): Promise<Response> {
  // eslint-disable-next-line @typescript-eslint/no-unused-vars -- `anonymous` is not a fetch option
  const { body, idempotencyKey, headers, anonymous, ...init } = options;
  return fetch(`${API_BASE_URL}/api/v1${path}`, {
    ...init,
    credentials: "include",
    headers: {
      Accept: "application/json",
      ...(body !== undefined && { "Content-Type": "application/json" }),
      ...(token && { Authorization: `Bearer ${token}` }),
      ...(idempotencyKey && { "Idempotency-Key": idempotencyKey }),
      ...headers,
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
}

/**
 * Calls the API at `/api/v1{path}`. On a 401 from a protected endpoint it refreshes the session
 * once and retries the request once. If the session cannot be renewed, the session-expired
 * handler runs and the original 401 is thrown. Errors are thrown as {@link ApiError}.
 * With `anonymous`, no token is sent and a 401 is thrown as it is.
 */
export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const tokenUsed = options.anonymous ? null : accessToken;
  let response = await send(path, options, tokenUsed);

  if (response.status === 401 && !options.anonymous && !isAuthPath(path)) {
    // Another request may already have renewed the token while this one was in flight.
    const token =
      accessToken && accessToken !== tokenUsed ? accessToken : await refreshSession();
    if (token) {
      response = await send(path, options, token);
    }
    if (!token || response.status === 401) {
      const error = await toApiError(response);
      accessToken = null;
      sessionExpiredHandler?.();
      throw error;
    }
  }

  if (!response.ok) throw await toApiError(response);
  return response.status === 204 ? (undefined as T) : ((await response.json()) as T);
}
