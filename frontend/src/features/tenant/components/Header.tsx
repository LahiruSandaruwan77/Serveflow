import { Icon } from "@/components/ui/Icon";
import { Logo } from "@/components/ui/Logo";
import { membershipScope } from "@/features/auth/components/WorkspacePicker";
import type { Me, Membership } from "@/features/auth/types";
import { initials } from "@/lib/initials";

/**
 * Top bar ported from design/demo-ui `DashboardHeader` (`.dashboard-header`): breadcrumb and page
 * title, tenant and scope chips, avatar. Below 1024px it gets the menu button and logo
 * (`.showcase-responsive-menu`); the chips hide below 760px.
 */
export function Header({
  title,
  membership,
  me,
  onOpenMenu,
  menuOpen,
  menuButtonRef,
}: {
  title: string;
  membership: Membership;
  me: Me;
  onOpenMenu: () => void;
  menuOpen: boolean;
  menuButtonRef: React.Ref<HTMLButtonElement>;
}) {
  return (
    // Solid white (no backdrop blur: it repaints on every scroll frame on low-end phones). The
    // safe-area padding keeps it clear of the status bar when installed as an app.
    <header className="sticky top-0 z-20 box-content flex h-14 items-center justify-between gap-3 bg-white px-4 pt-[env(safe-area-inset-top)] sm:h-16 sm:px-5 lg:h-[72px] lg:px-8">
      <div className="flex min-w-0 items-center gap-3">
        <button
          ref={menuButtonRef}
          type="button"
          onClick={onOpenMenu}
          aria-label="Open navigation"
          aria-expanded={menuOpen}
          aria-controls="sf-sidebar"
          className="grid h-11 w-11 shrink-0 place-items-center rounded-[10px] border border-line bg-white text-brand transition-transform duration-[var(--sf-duration-press)] ease-sf-out focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 active:scale-95 lg:hidden"
        >
          <Icon name="menu" size={18} />
        </button>
        <span className="hidden sm:block lg:hidden">
          <Logo className="origin-left scale-[0.78]" />
        </span>
        <div className="flex min-w-0 flex-col">
          <small className="hidden truncate text-xs text-[#94a3b8] sm:block">
            {membership.tenantName} / {title}
          </small>
          <b className="truncate text-base font-bold text-ink lg:text-lg">{title}</b>
        </div>
      </div>

      <div className="flex items-center gap-2">
        <Chip label="Tenant" value={membership.tenantName} badge={initials(membership.tenantName)} />
        <Chip label="Scope" value={membershipScope(membership)} badge={<Icon name="store" size={13} />} />
        <span
          className="grid h-9 w-9 shrink-0 place-items-center rounded-full bg-brand-soft text-xs font-extrabold text-brand"
          title={me.fullName}
          aria-hidden
        >
          {initials(me.fullName)}
        </span>
      </div>
    </header>
  );
}

function Chip({ label, value, badge }: { label: string; value: string; badge: React.ReactNode }) {
  return (
    <span className="hidden min-h-11 items-center gap-2 rounded-[10px] border border-line bg-white px-2 py-1 md:flex">
      <i className="grid h-7 w-7 place-items-center rounded-lg bg-brand-soft text-[11px] font-extrabold not-italic text-brand">
        {badge}
      </i>
      <span className="flex max-w-40 flex-col pr-1">
        <small className="text-[10px] font-bold uppercase tracking-[0.06em] text-[#94a3b8]">{label}</small>
        <b className="truncate text-[13px] font-semibold text-ink">{value}</b>
      </span>
    </span>
  );
}
