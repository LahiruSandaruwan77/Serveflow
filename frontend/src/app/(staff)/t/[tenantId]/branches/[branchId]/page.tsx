import type { Metadata } from "next";

import { BranchSettingsPage } from "@/features/branches/components/BranchSettingsPage";

export const metadata: Metadata = { title: "Branch settings" };

/** FR-012, FR-013, FR-073, SRS 2.5. */
export default async function Page({ params }: { params: Promise<{ branchId: string }> }) {
  const { branchId } = await params;
  return <BranchSettingsPage branchId={branchId} />;
}
