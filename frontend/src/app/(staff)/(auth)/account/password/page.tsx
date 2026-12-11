import type { Metadata } from "next";

import { ChangePasswordScreen } from "@/features/auth/components/ChangePasswordScreen";

export const metadata: Metadata = { title: "Change password", robots: { index: false, follow: false } };

/** FR-071. `?next=` is validated in the client (safeNext). */
export default async function ChangePasswordPage({
  searchParams,
}: {
  searchParams: Promise<{ next?: string | string[] }>;
}) {
  const { next } = await searchParams;
  return <ChangePasswordScreen next={typeof next === "string" ? next : null} />;
}
