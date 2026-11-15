import type { ReactNode } from "react";

import Link from "next/link";

const nav = [
  ["", "Dashboard"],
  ["/orders", "Orders"],
  ["/menu", "Menu"],
  ["/tables", "Tables & QR"],
  ["/branches", "Branches"],
  ["/staff", "Staff"],
  ["/reports", "Reports"],
  ["/settings", "Settings"],
] as const;

/** Restaurant dashboard shell for OWNER and MANAGER. Tenant id comes from the URL (ADR-02). */
export default async function TenantLayout({
  children,
  params,
}: {
  children: ReactNode;
  params: Promise<{ tenantId: string }>;
}) {
  const { tenantId } = await params;
  return (
    <div className="flex min-h-screen">
      <aside className="w-56 shrink-0 border-r border-slate-200 bg-white p-4">
        <p className="mb-4 font-semibold">Serveflow</p>
        <nav className="flex flex-col gap-1 text-sm">
          {nav.map(([path, label]) => (
            <Link key={label} href={`/t/${tenantId}${path}`} className="rounded px-2 py-1.5 hover:bg-slate-100">
              {label}
            </Link>
          ))}
        </nav>
      </aside>
      <div className="flex-1">{children}</div>
    </div>
  );
}
