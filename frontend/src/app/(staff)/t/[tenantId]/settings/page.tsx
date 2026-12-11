import type { Metadata } from "next";

import { BusinessSettingsPage } from "@/features/settings/components/BusinessSettingsPage";

export const metadata: Metadata = { title: "Business settings" };

/** FR-010, FR-072, BR-017. OWNER only. */
export default function Page() {
  return <BusinessSettingsPage />;
}
