import type { Metadata } from "next";

import { DashboardHome } from "@/features/tenant/components/DashboardHome";

export const metadata: Metadata = { title: "Dashboard" };

/** UC-01 next steps; FR-061 dashboard widgets come with orders. */
export default function DashboardPage() {
  return <DashboardHome />;
}
