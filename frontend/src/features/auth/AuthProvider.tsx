"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";

import { useRouter } from "next/navigation";

import { ApiError, getAccessToken, onSessionExpired, refreshSession } from "@/lib/api/client";

import * as authApi from "./api";
import type { Me } from "./types";

/**
 * Auth state for staff pages (ADR-03, FR-001, FR-002, FR-069).
 * - The access token stays in the API client's memory; this context only holds `me`.
 * - On first mount it restores the session once from the refresh cookie, then loads `/me`.
 * - When the API client cannot renew the session, the user is sent to `/login?next=…`.
 * - "signed-out" is "anonymous" after an explicit logout, so protected pages don't add `?next=`.
 */
export type AuthStatus = "loading" | "authenticated" | "anonymous" | "signed-out" | "unavailable";

interface AuthContextValue {
  status: AuthStatus;
  me: Me | null;
  login: (email: string, password: string) => Promise<Me>;
  logout: () => Promise<void>;
  /** Reloads `/me`, e.g. after the user's memberships may have changed. */
  reloadMe: () => Promise<void>;
  /** Tries the session restore again after a network failure. */
  retry: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

const PUBLIC_AUTH_PATHS = /^\/(login|register)(\/|$)/;

async function restoreSession(): Promise<Me | null> {
  const token = getAccessToken() ?? (await refreshSession());
  return token ? authApi.fetchMe() : null;
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const router = useRouter();
  const [status, setStatus] = useState<AuthStatus>("loading");
  const [me, setMe] = useState<Me | null>(null);
  const started = useRef(false);

  const restore = useCallback(() => {
    restoreSession()
      .then((user) => {
        setMe(user);
        setStatus(user ? "authenticated" : "anonymous");
      })
      // A 401 here means the session ended while loading /me; anything else is a network or server
      // failure, which must not look like a logout.
      .catch((error: unknown) =>
        setStatus(error instanceof ApiError && error.status === 401 ? "anonymous" : "unavailable"),
      );
  }, []);

  // Restore once per page load. The ref also absorbs React StrictMode's second effect run, and
  // refreshSession() is single-flight, so the refresh cookie is never sent twice (ADR-03).
  useEffect(() => {
    if (started.current) return;
    started.current = true;
    restore();
  }, [restore]);

  useEffect(
    () =>
      onSessionExpired(() => {
        setMe(null);
        setStatus("anonymous");
        const { pathname, search } = window.location;
        if (!PUBLIC_AUTH_PATHS.test(pathname)) {
          router.replace(`/login?next=${encodeURIComponent(pathname + search)}`);
        }
      }),
    [router],
  );

  const login = useCallback(async (email: string, password: string) => {
    await authApi.login(email, password);
    const user = await authApi.fetchMe();
    setMe(user);
    setStatus("authenticated");
    return user;
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } catch {
      // The server always clears the cookie; a network failure still ends the local session.
    }
    setMe(null);
    setStatus("signed-out");
    router.replace("/login");
  }, [router]);

  const reloadMe = useCallback(async () => {
    setMe(await authApi.fetchMe());
  }, []);

  const retry = useCallback(() => {
    setStatus("loading");
    restore();
  }, [restore]);

  const value = useMemo(
    () => ({ status, me, login, logout, reloadMe, retry }),
    [status, me, login, logout, reloadMe, retry],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used inside <AuthProvider>");
  return context;
}
