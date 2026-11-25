import Link from "next/link";

import { Icon } from "@/components/ui/Icon";
import { Logo } from "@/components/ui/Logo";
import type { Me, Membership } from "@/features/auth/types";

import { NotificationsButton } from "./NotificationsButton";
import { TenantSwitcher } from "./TenantSwitcher";

/**
 * Top bar ported from design/demo-ui `DashboardHeader` (`.dashboard-header`): breadcrumb and page
 * title, one tenant · scope pill and the notifications bell. The account (avatar, name, log out) lives only in the sidebar
 * footer, which is the "More" drawer on phones and tablets. In that shell the left side shows the
 * logo mark on the left, the page name centred and the bell on the right (no menu button). The pill hides below 768px.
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
        {/* Phones and tablets: the logo mark (links home). */}
        <Link
          href={`/t/${membership.tenantId}`}
          aria-label="Serveflow dashboard"
          className="shrink-0 rounded-lg focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 desk:hidden"
        >
          <Logo markOnly />
        </Link>
        {/* Phones and tablets: the page name centred between the logo and the bell. */}
        <b className="pointer-events-none absolute left-1/2 max-w-[50%] -translate-x-1/2 truncate text-[17px] font-bold tracking-[-0.015em] text-ink md:max-w-[34%] desk:hidden">
          {title}
        </b>
        {/* Desktop: breadcrumb and title on the left. */}
        <div className="hidden min-w-0 flex-col desk:flex">
          <small className="truncate text-xs text-[#94a3b8]">
            {membership.tenantName} / {title}
          </small>
          <b className="truncate text-lg font-bold tracking-[-0.015em] text-ink">{title}</b>
        </div>
      </div>

      <div className="flex min-w-0 items-center gap-3">
        {/* Which business and branches this view covers; switches workspace when there are several. */}
        <div className="hidden md:block">
          <TenantSwitcher me={me} membership={membership} variant="pill" />
        </div>
        <NotificationsButton />
      </div>
    </header>
  );
}
