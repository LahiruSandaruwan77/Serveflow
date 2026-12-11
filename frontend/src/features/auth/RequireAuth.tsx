"use client";

import { useEffect, type ReactNode } from "react";

import { useRouter } from "next/navigation";

import { useAuth } from "./AuthProvider";
import type { Me } from "./types";

/**
 * Renders `children` only for a signed-in user. An anonymous visitor goes to `/login?next=` this
 * page (path and query), and after an explicit logout to `/login`. A page only for signed-in
 * users that is not inside the tenant shell (which has its own guard) wraps itself in this.
 */
export function RequireAuth({
  children,
  loading,
  unavailable,
}: {
  children: (me: Me) => ReactNode;
  /** Shown while the session is restored and while the redirect runs. */
  loading: ReactNode;
  /** Shown when the session couldn't be checked (network or server failure). */
  unavailable: (retry: () => void) => ReactNode;
}) {
  const { status, me, retry } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (status === "anonymous") {
      const { pathname, search } = window.location;
      router.replace(`/login?next=${encodeURIComponent(pathname + search)}`);
    }
    if (status === "signed-out") router.replace("/login");
  }, [status, router]);

  if (status === "unavailable") return unavailable(retry);
  if (status !== "authenticated" || !me) return loading;
  return children(me);
}
