import type { Metadata } from "next";

import { LoginScreen } from "@/features/auth/components/LoginScreen";

// `?next=` can hold an invitation link's path (FR-074), so the page sends no Referer.
export const metadata: Metadata = { title: "Log in", referrer: "no-referrer" };

/**
 * FR-001, FR-003, FR-069, FR-070. `?next=` is validated in the client (safeNext); `?notice=`
 * shows a known success banner only.
 */
export default async function LoginPage({
  searchParams,
}: {
  searchParams: Promise<{ next?: string | string[]; notice?: string | string[] }>;
}) {
  const { next, notice } = await searchParams;
  return (
    <LoginScreen
      next={typeof next === "string" ? next : null}
      notice={typeof notice === "string" ? notice : null}
    />
  );
}
