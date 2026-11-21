import type { Metadata } from "next";

import { BranchesPage } from "@/features/branches/components/BranchesPage";

export const metadata: Metadata = { title: "Branches" };

/** FR-006, FR-012, FR-013, BR-004. */
export default function Page() {
  return <BranchesPage />;
}
