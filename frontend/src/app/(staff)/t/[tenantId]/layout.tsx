import type { ReactNode } from "react";

import { TenantShell } from "@/features/tenant/components/TenantShell";

/** Restaurant dashboard shell. The tenant id comes from the URL (ADR-02). */
export default async function TenantLayout({
  children,
  params,
}: {
  children: ReactNode;
  params: Promise<{ tenantId: string }>;
}) {
  const { tenantId } = await params;
  return <TenantShell tenantId={tenantId}>{children}</TenantShell>;
}
