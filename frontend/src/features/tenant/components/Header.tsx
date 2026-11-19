import Link from "next/link";

import { Icon } from "@/components/ui/Icon";
import { Logo } from "@/components/ui/Logo";
import { membershipScope } from "@/features/auth/components/WorkspacePicker";
import type { Me, Membership } from "@/features/auth/types";
import { initials } from "@/lib/initials";

/**
 * Top bar ported from design/demo-ui `DashboardHeader` (`.dashboard-header`): breadcrumb and page
 * title, one tenant · scope pill, avatar. In the phone/tablet shell navigation lives in the bottom bar
 * (BottomNav), so the left side shows the logo mark and the page name (no menu button). The pill hides below 768px.
 */
export function Header({
  title,
  membership,
  me,
  railOpen,
  onToggleRail,
}: {
  title: string;
  membership: Membership;
  me: Me;
  railOpen: boolean;
  onToggleRail: () => void;
}) {
  return (
    // Solid white (no backdrop blur: it repaints on every scroll frame on low-end phones). The
    // safe-area padding keeps it clear of the status bar when installed as an app.
    <header className="sticky top-0 z-20 box-content flex h-14 items-center justify-between gap-3 bg-white px-4 pt-[env(safe-area-inset-top)] sm:h-16 sm:px-5 desk:h-[72px] desk:px-8">
      <div className="flex min-w-0 items-center gap-3">
        {/* Desktop and large tablets: opens and closes the sidebar rail (touch has no hover). */}
        <button
          type="button"
          onClick={onToggleRail}
          aria-expanded={railOpen}
          aria-controls="sf-sidebar"
          aria-label={railOpen ? "Collapse sidebar" : "Expand sidebar"}
          className="hidden h-10 w-10 shrink-0 place-items-center rounded-[10px] text-muted transition-[background-color,color,transform] duration-[var(--sf-duration-press)] ease-sf-out hover:bg-surface-2 hover:text-ink focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 active:scale-95 desk:grid"
        >
          <Icon name="menu" size={18} />
        </button>
        {/* Phones and tablets: the logo mark (links home) and the page name. */}
        <Link
          href={`/t/${membership.tenantId}`}
          aria-label="Serveflow dashboard"
          className="shrink-0 rounded-lg focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 desk:hidden"
        >
          <Logo markOnly />
        </Link>
        <div className="flex min-w-0 flex-col">
          <small className="hidden truncate text-xs text-[#94a3b8] desk:block">
            {membership.tenantName} / {title}
          </small>
          <b className="truncate text-[17px] font-bold tracking-[-0.015em] text-ink desk:text-lg">{title}</b>
        </div>
      </div>

      <div className="flex items-center gap-2">
        {/* One quiet pill: which business and which branches this view covers. */}
        <span className="hidden h-9 max-w-72 items-center gap-2 rounded-full bg-surface-2 px-3 text-[13px] md:flex">
          <Icon name="store" size={15} className="shrink-0 text-muted" />
          <b className="truncate font-semibold text-ink">{membership.tenantName}</b>
          <span aria-hidden className="text-[#cbd5e1]">·</span>
          <span className="shrink-0 text-muted">{membershipScope(membership)}</span>
        </span>
        <span
          // The sidebar footer shows the account from 1024px, so the header avatar is phones/tablets only.
          className="grid h-9 w-9 shrink-0 place-items-center rounded-full bg-brand-soft text-xs font-extrabold text-brand desk:hidden"
          title={me.fullName}
          aria-hidden
        >
          {initials(me.fullName)}
        </span>
      </div>
    </header>
  );
}
