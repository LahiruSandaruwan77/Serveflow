import type { Metadata } from "next";

import { ResetPasswordScreen } from "@/features/auth/components/ResetPasswordScreen";

// The token is in the path: keep the page out of search engines and out of Referer headers.
export const metadata: Metadata = {
  title: "Set a new password",
  robots: { index: false, follow: false },
  referrer: "no-referrer",
};

/** FR-075. */
export default async function ResetPasswordPage({ params }: { params: Promise<{ token: string }> }) {
  const { token } = await params;
  return <ResetPasswordScreen token={token} />;
}
