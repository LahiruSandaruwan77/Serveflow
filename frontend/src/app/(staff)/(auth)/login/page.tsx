import type { Metadata } from "next";

import { LoginScreen } from "@/features/auth/components/LoginScreen";

export const metadata: Metadata = { title: "Log in" };

/** FR-001, FR-003, FR-069, FR-070. `?next=` is validated in the client (safeNext). */
export default async function LoginPage({
  searchParams,
}: {
  searchParams: Promise<{ next?: string | string[] }>;
}) {
  const { next } = await searchParams;
  return <LoginScreen next={typeof next === "string" ? next : null} />;
}
