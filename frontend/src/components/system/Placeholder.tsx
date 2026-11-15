import type { ReactNode } from "react";

/** Temporary page body used until a feature is built. Lists the SRS requirements it covers. */
export function Placeholder({
  title,
  requirements,
  children,
}: {
  title: string;
  requirements: string;
  children?: ReactNode;
}) {
  return (
    <main className="mx-auto max-w-3xl p-8">
      <h1 className="text-2xl font-semibold text-slate-900">{title}</h1>
      <p className="mt-2 text-sm text-slate-500">Not built yet. Covers {requirements}.</p>
      {children && <div className="mt-6 text-slate-700">{children}</div>}
    </main>
  );
}
