import type { ReactNode } from "react";

/** Page title block inside the dashboard canvas (design/demo-ui `.phase-title` pattern). */
export function PageHeader({
  title,
  description,
  actions,
}: {
  title: string;
  description?: ReactNode;
  actions?: ReactNode;
}) {
  return (
    <div className="mb-6 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
      <div className="min-w-0">
        <h1 className="text-[24px] font-bold leading-tight tracking-[-0.03em] text-ink sm:text-[28px]">{title}</h1>
        {description && <p className="mt-1.5 max-w-3xl text-[15px] text-muted">{description}</p>}
      </div>
      {actions && <div className="flex shrink-0 gap-2.5">{actions}</div>}
    </div>
  );
}
