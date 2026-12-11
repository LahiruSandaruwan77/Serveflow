import type { Metadata } from "next";

import { StaffPage } from "@/features/staff/components/StaffPage";

export const metadata: Metadata = { title: "Staff" };

/** FR-015–FR-019, FR-074, FR-075, UC-10, SRS 2.5. `?tab=invitations` opens the second tab. */
export default async function Page({ searchParams }: { searchParams: Promise<{ tab?: string | string[] }> }) {
  const { tab } = await searchParams;
  return <StaffPage initialTab={tab === "invitations" ? "invitations" : "members"} />;
}
