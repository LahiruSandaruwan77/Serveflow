import type { Metadata } from "next";

import { InvitationScreen } from "@/features/invitations/components/InvitationScreen";

// The token is in the path: keep the page out of search engines and out of Referer headers.
export const metadata: Metadata = {
  title: "Invitation",
  robots: { index: false, follow: false },
  referrer: "no-referrer",
};

/** FR-074, BR-036, UC-10. */
export default async function InvitationPage({ params }: { params: Promise<{ token: string }> }) {
  const { token } = await params;
  return <InvitationScreen token={token} />;
}
