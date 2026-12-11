"use client";

import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  useSyncExternalStore,
  type ReactNode,
} from "react";

import { usePathname, useRouter } from "next/navigation";

import { Button, ButtonLink } from "@/components/ui/Button";
import { Icon } from "@/components/ui/Icon";
import { Logo } from "@/components/ui/Logo";
import { Skeleton } from "@/components/ui/Skeleton";
import { StateCard } from "@/components/ui/StateCard";
import { useAuth } from "@/features/auth/AuthProvider";
import { changePasswordHref, forcedPasswordRedirect } from "@/features/auth/landing";
import type { Me, Membership } from "@/features/auth/types";
import { ApiError } from "@/lib/api/client";
import { cn } from "@/lib/cn";

import { bottomNavFor, pageTitle } from "../navigation";
import { TenantContext, type TenantContextValue } from "../TenantContext";
import { BottomNav } from "./BottomNav";
import { Header } from "./Header";
import { PageSkeleton } from "./PageSkeleton";
import { Sidebar } from "./Sidebar";

/*
 * Restaurant dashboard shell for /t/{tenantId} (issue #17, ADR-02, BR-031, FR-070, NFR-019).
 * Follows design/demo-ui's "Unified Dashboard Shell" rule: one white sidebar + header surface,
 * the canvas with a 30px top-left corner on desktop and both top corners on tablet/mobile.
 */

type Blocked = "not-found" | "suspended" | "inactive";

const TENANT_ERRORS: Record<string, Blocked> = {
  TENANT_NOT_FOUND: "not-found",
  TENANT_SUSPENDED: "suspended",
  MEMBERSHIP_INACTIVE: "inactive",
};

/** Same as the `desk:` variant in globals.css. */
const DESKTOP = "(min-width: 1024px)";
/** Hover intent: how long the mouse rests on the rail before it opens. */
const RAIL_HOVER_MS = 120;
function useIsDesktop(): boolean {
  return useSyncExternalStore(
    (onChange) => {
      const query = window.matchMedia(DESKTOP);
      query.addEventListener("change", onChange);
      return () => query.removeEventListener("change", onChange);
    },
    () => window.matchMedia(DESKTOP).matches,
    () => true,
  );
}

export function TenantShell({ tenantId, children }: { tenantId: string; children: ReactNode }) {
  const { status, me, logout, retry } = useAuth();
  const router = useRouter();
  const pathname = usePathname();
  // A temporary password holds the user on the change page until it is replaced (FR-071).
  const mustChangePassword = status === "authenticated" && Boolean(me?.mustChangePassword);

  // No session: go to login and come back here afterwards. After an explicit logout, no `next`.
  useEffect(() => {
    if (status === "anonymous") router.replace(`/login?next=${encodeURIComponent(pathname)}`);
    if (status === "signed-out") router.replace("/login");
  }, [status, pathname, router]);

  useEffect(() => {
    if (!mustChangePassword) return;
    const href = forcedPasswordRedirect(me, window.location.pathname + window.location.search);
    if (href) router.replace(href);
  }, [mustChangePassword, me, router]);

  if (status === "loading" || status === "anonymous" || status === "signed-out" || mustChangePassword) {
    return <ShellLoading tenantId={tenantId} />;
  }
  if (status === "unavailable" || !me) {
    return (
      <BlockedPage>
        <StateCard
          icon="alert"
          tone="error"
          title="Serveflow couldn't be reached"
          headingLevel={1}
          actions={
            <Button variant="outline" icon="refresh" onClick={retry}>
              Try again
            </Button>
          }
        >
          We couldn&apos;t load your account. Check your connection and try again. Your data has not
          been changed.
        </StateCard>
      </BlockedPage>
    );
  }

  const membership = me.memberships.find((m) => m.tenantId === tenantId);
  if (!membership) return <TenantBlocked kind="not-found" me={me} tenantId={tenantId} onLogout={logout} />;
  if (membership.tenantStatus === "SUSPENDED") {
    return <TenantBlocked kind="suspended" me={me} tenantId={tenantId} onLogout={logout} />;
  }

  return (
    <ActiveShell key={tenantId} tenantId={tenantId} membership={membership} me={me} onLogout={logout}>
      {children}
    </ActiveShell>
  );
}

function ActiveShell({
  tenantId,
  membership,
  me,
  onLogout,
  children,
}: {
  tenantId: string;
  membership: Membership;
  me: Me;
  onLogout: () => Promise<void>;
  children: ReactNode;
}) {
  const pathname = usePathname();
  const router = useRouter();
  const { reloadMe } = useAuth();
  const isDesktop = useIsDesktop();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [blocked, setBlocked] = useState<Blocked | null>(null);
  const moreButtonRef = useRef<HTMLButtonElement>(null);
  const drawerRef = useRef<HTMLElement>(null);
  const drawerVisible = drawerOpen && !isDesktop;

  const closeDrawer = useCallback(() => setDrawerOpen(false), []);
  const swipe = useSwipeToClose(drawerRef, drawerVisible, closeDrawer);

  // Desktop / large-tablet rail: opens on mouse hover (after a short intent delay) and on keyboard
  // focus, closes when the mouse or focus leaves. On touch there is no hover, so the header toggle
  // opens it and choosing a page closes it again.
  const [railOpen, setRailOpen] = useState(false);
  const railTimer = useRef<number | undefined>(undefined);
  const railByToggle = useRef(false);
  const toggleRail = () => {
    railByToggle.current = !railOpen;
    setRailOpen((open) => !open);
  };
  const rail = {
    onPointerEnter(event: React.PointerEvent) {
      if (!isDesktop || event.pointerType !== "mouse") return;
      window.clearTimeout(railTimer.current);
      railTimer.current = window.setTimeout(() => setRailOpen(true), RAIL_HOVER_MS);
    },
    onPointerLeave(event: React.PointerEvent) {
      if (!isDesktop || event.pointerType !== "mouse") return;
      window.clearTimeout(railTimer.current);
      if (!railByToggle.current) setRailOpen(false);
    },
    onFocus(event: React.FocusEvent) {
      if (isDesktop && (event.target as HTMLElement).matches(":focus-visible")) setRailOpen(true);
    },
    onBlur(event: React.FocusEvent<HTMLElement>) {
      if (isDesktop && !railByToggle.current && !event.currentTarget.contains(event.relatedTarget as Node)) {
        setRailOpen(false);
      }
    },
  };
  const onNavigate = () => {
    closeDrawer();
    if (railByToggle.current) {
      railByToggle.current = false;
      setRailOpen(false);
    }
  };
  useEffect(() => () => window.clearTimeout(railTimer.current), []);

  // Drawer: Escape closes it, focus moves in on open and back to the More button on close,
  // and the page behind does not scroll.
  useEffect(() => {
    if (!drawerVisible) return;
    drawerRef.current?.style.removeProperty("transform");
    drawerRef.current?.style.removeProperty("transition");
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    drawerRef.current?.querySelector<HTMLElement>("a, button")?.focus();
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") setDrawerOpen(false);
    };
    document.addEventListener("keydown", onKey);
    const moreButton = moreButtonRef.current;
    return () => {
      document.body.style.overflow = previousOverflow;
      document.removeEventListener("keydown", onKey);
      moreButton?.focus();
    };
  }, [drawerVisible]);

  const reportTenantError = useCallback(
    (error: unknown) => {
      // The server says the password must change first (FR-071), though `me` may not know yet.
      if (error instanceof ApiError && error.code === "PASSWORD_CHANGE_REQUIRED") {
        void reloadMe().catch(() => undefined);
        router.replace(changePasswordHref(window.location.pathname + window.location.search));
        return true;
      }
      const kind = error instanceof ApiError && error.code ? TENANT_ERRORS[error.code] : undefined;
      if (kind) setBlocked(kind);
      return Boolean(kind);
    },
    [reloadMe, router],
  );

  const context = useMemo<TenantContextValue>(
    () => ({ tenantId, membership, me, isOwner: membership.role === "OWNER", reportTenantError }),
    [tenantId, membership, me, reportTenantError],
  );

  if (blocked) return <TenantBlocked kind={blocked} me={me} tenantId={tenantId} onLogout={onLogout} />;

  const title = pageTitle(pathname.slice(`/t/${tenantId}`.length));
  const bottomItems = bottomNavFor(membership.role).map((item) => item.label);

  return (
    <TenantContext.Provider value={context}>
      <a
        href="#sf-main"
        className="sr-only z-50 rounded-control bg-white px-4 py-2 text-sm font-semibold text-brand shadow-card focus:not-sr-only focus:fixed focus:left-4 focus:top-3"
      >
        Skip to content
      </a>
      <div className="sf-shell min-h-dvh bg-white" data-rail={isDesktop && railOpen ? "open" : "closed"}>
        {/* Scrim: always mounted in the phone/tablet shell so it can fade out as well as in (opacity only; no
            backdrop blur, which is costly on low-end phones). */}
        {!isDesktop && (
          <div
            aria-hidden
            onClick={closeDrawer}
            className={cn(
              "fixed inset-0 z-30 bg-[#0f172a]/40 transition-opacity duration-[var(--sf-duration-sheet)] ease-sf-drawer",
              drawerOpen ? "opacity-100" : "pointer-events-none opacity-0",
            )}
          />
        )}
        <aside
          id="sf-sidebar"
          ref={drawerRef}
          aria-label="Sidebar"
          inert={!isDesktop && !drawerOpen}
          {...swipe}
          {...rail}
          className={cn(
            // In the phone/tablet shell: the "More" drawer, sliding in from the right (next to the More button).
            // In the desktop shell: the static left sidebar.
            "fixed inset-y-0 right-0 z-40 w-[min(86vw,320px)] overflow-hidden overscroll-contain rounded-l-[24px] transition-transform duration-[var(--sf-duration-sheet)] ease-sf-drawer",
            // Desktop and large tablets: an icon rail that opens and closes by itself (.sf-rail).
            "sf-rail desk:left-0 desk:right-auto desk:translate-x-0 desk:rounded-none",
            "touch-pan-y desk:touch-auto",
            drawerOpen ? "translate-x-0 shadow-[0_20px_50px_rgba(15,23,42,0.25)]" : "translate-x-full",
          )}
        >
          {drawerVisible && (
            <button
              type="button"
              onClick={closeDrawer}
              aria-label="Close menu"
              className="absolute right-3 top-[calc(env(safe-area-inset-top)+0.75rem)] z-10 grid h-11 w-11 place-items-center rounded-[10px] text-muted transition-transform duration-[var(--sf-duration-press)] ease-sf-out hover:bg-surface-2 focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30 active:scale-95"
            >
              <Icon name="close" size={18} />
            </button>
          )}
          <Sidebar
            tenantId={tenantId}
            membership={membership}
            me={me}
            hideOnMobile={bottomItems}
            onNavigate={onNavigate}
            onLogout={() => void onLogout()}
          />
        </aside>

        <div className="sf-shell-content">
          <Header title={title} membership={membership} me={me} railOpen={railOpen} onToggleRail={toggleRail} />
          <main
            id="sf-main"
            tabIndex={-1}
            className="min-h-[calc(100dvh-56px)] rounded-t-[var(--sf-dashboard-canvas-radius)] bg-canvas px-4 pb-[calc(env(safe-area-inset-bottom)+7.5rem)] pt-5 desk:pb-16 outline-none sm:min-h-[calc(100dvh-64px)] sm:px-6 sm:pt-7 desk:min-h-[calc(100dvh-72px)] desk:rounded-tr-none desk:px-8 desk:pt-8"
          >
            <div className="mx-auto w-full max-w-[var(--sf-dashboard-content-max)]">
              {children}
            </div>
          </main>
        </div>

        <BottomNav
          tenantId={tenantId}
          role={membership.role}
          moreOpen={drawerOpen}
          onMore={() => setDrawerOpen((open) => !open)}
          moreButtonRef={moreButtonRef}
        />
      </div>
    </TenantContext.Provider>
  );
}

/**
 * Skeleton of the whole shell while the session is restored, laid out exactly like the real one
 * (rail from 1024px, header, canvas with the current page's skeleton, bottom bar below 1024px) so
 * nothing moves when it arrives. Ported from design/demo-ui `.dashboard-loading-state`.
 */
function ShellLoading({ tenantId }: { tenantId: string }) {
  const pathname = usePathname();
  return (
    <div className="min-h-dvh bg-white" role="status" aria-label="Loading your dashboard">
      <div className="fixed inset-y-0 left-0 hidden w-[var(--sf-dashboard-rail-width)] flex-col items-center px-4 pb-4 pt-5 desk:flex">
        <Skeleton className="h-8 w-8 rounded-[9px]" />
        <Skeleton className="mt-5 h-12 w-12 rounded-xl" />
        <div className="mt-5 flex flex-col gap-2">
          {Array.from({ length: 6 }, (_, i) => (
            <Skeleton key={i} className="h-10 w-12 rounded-[10px]" />
          ))}
        </div>
        <Skeleton className="mt-auto h-10 w-10 rounded-full" />
      </div>

      <div className="desk:pl-[var(--sf-dashboard-rail-width)]">
        <div className="flex h-14 items-center justify-between gap-3 px-4 sm:h-16 sm:px-5 desk:h-[72px] desk:px-8">
          <div className="flex items-center gap-3">
            <Skeleton className="h-8 w-8 rounded-[9px] desk:h-10 desk:w-10 desk:rounded-[10px]" />
            <Skeleton className="h-5 w-28" />
          </div>
          <div className="flex items-center gap-2">
            <Skeleton className="hidden h-9 w-52 rounded-full md:block" />
            <Skeleton className="h-9 w-9 rounded-full desk:hidden" />
          </div>
        </div>
        <div className="min-h-[calc(100dvh-56px)] rounded-t-[var(--sf-dashboard-canvas-radius)] bg-canvas px-4 pb-32 pt-5 sm:min-h-[calc(100dvh-64px)] sm:px-6 sm:pt-7 desk:min-h-[calc(100dvh-72px)] desk:rounded-tr-none desk:px-8 desk:pb-16 desk:pt-8">
          <div className="mx-auto w-full max-w-[var(--sf-dashboard-content-max)]">
            <PageSkeleton subPath={pathname.slice(`/t/${tenantId}`.length)} />
          </div>
        </div>
      </div>

      <div className="fixed inset-x-0 bottom-0 bg-white pb-[env(safe-area-inset-bottom)] desk:hidden">
        <div className="mx-auto flex h-16 max-w-2xl items-center px-1 sm:px-4">
          {Array.from({ length: 3 }, (_, i) => (
            <div key={i} className="flex flex-1 flex-col items-center gap-1.5 sm:flex-row sm:justify-center">
              <Skeleton className="h-6 w-6 rounded-md" />
              <Skeleton className="h-2.5 w-12 sm:h-3 sm:w-16" />
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

function BlockedPage({ children }: { children: ReactNode }) {
  return (
    <main className="flex min-h-dvh flex-col items-center bg-canvas px-4 pb-[max(2rem,env(safe-area-inset-bottom))] pt-[calc(env(safe-area-inset-top)+2rem)] sm:justify-center">
      <Logo className="mb-8" />
      <div className="sf-page-enter w-full max-w-lg">{children}</div>
    </main>
  );
}

/** Full-page explanation when this tenant can't be opened (BR-031, FR-007, FR-008). */
function TenantBlocked({
  kind,
  me,
  tenantId,
  onLogout,
}: {
  kind: Blocked;
  me: Me;
  tenantId: string;
  onLogout: () => Promise<void>;
}) {
  const others = me.memberships.filter((m) => m.tenantId !== tenantId && m.tenantStatus === "ACTIVE");
  const tenantName = me.memberships.find((m) => m.tenantId === tenantId)?.tenantName;
  const copy = {
    "not-found": {
      icon: "search" as const,
      tone: "brand" as const,
      title: "Restaurant not found",
      body: "This restaurant doesn't exist, or your account doesn't have access to it. Check the link, or open one of your workspaces.",
    },
    suspended: {
      icon: "lock" as const,
      tone: "warning" as const,
      title: `${tenantName ?? "This restaurant"} is suspended`,
      body: "The restaurant account has been suspended, so its dashboard, POS and QR ordering are paused. The owner can contact Serveflow support to restore access.",
    },
    inactive: {
      icon: "shield" as const,
      tone: "warning" as const,
      title: "Your access has been deactivated",
      body: "Your membership in this restaurant is no longer active. Ask the restaurant owner if you think this is a mistake.",
    },
  }[kind];

  const switchHref =
    others.length === 1 ? `/t/${others[0].tenantId}` : others.length > 1 ? "/login" : null;

  return (
    <BlockedPage>
      <StateCard
        icon={copy.icon}
        tone={copy.tone}
        title={copy.title}
        headingLevel={1}
        actions={
          <>
            {me.platformRole === "SUPER_ADMIN" && kind === "not-found" ? (
              <ButtonLink href="/admin">Go to platform admin</ButtonLink>
            ) : (
              switchHref && (
                <ButtonLink href={switchHref} icon="arrow">
                  {others.length === 1 ? `Open ${others[0].tenantName}` : "Choose a workspace"}
                </ButtonLink>
              )
            )}
            <Button variant="outline" icon="logout" onClick={() => void onLogout()}>
              Log out
            </Button>
          </>
        }
        footnote={`Signed in as ${me.email}`}
      >
        {copy.body}
      </StateCard>
    </BlockedPage>
  );
}

/**
 * Swipe the drawer to the right to close it (touch only). The drawer follows the finger with an
 * inline transform, then either snaps back or finishes closing with the normal CSS transition.
 */
function useSwipeToClose(
  ref: React.RefObject<HTMLElement | null>,
  enabled: boolean,
  onClose: () => void,
) {
  const start = useRef<{ x: number; y: number; t: number; dx: number; id: number; locked: boolean | null } | null>(null);

  const reset = () => {
    const el = ref.current;
    if (el) {
      el.style.transition = "";
      el.style.transform = "";
    }
  };

  return {
    onPointerDown(event: React.PointerEvent<HTMLElement>) {
      if (!enabled || event.pointerType === "mouse") return;
      start.current = { x: event.clientX, y: event.clientY, t: event.timeStamp, dx: 0, id: event.pointerId, locked: null };
    },
    onPointerMove(event: React.PointerEvent<HTMLElement>) {
      const s = start.current;
      const el = ref.current;
      if (!s || !el || event.pointerId !== s.id) return;
      const dx = event.clientX - s.x;
      const dy = event.clientY - s.y;
      // Decide once whether this gesture is a horizontal swipe or a vertical scroll.
      if (s.locked === null && Math.abs(dx) + Math.abs(dy) > 8) s.locked = Math.abs(dx) > Math.abs(dy);
      if (!s.locked) return;
      s.dx = Math.max(0, dx);
      el.style.transition = "none";
      el.style.transform = `translate3d(${s.dx}px, 0, 0)`;
    },
    onPointerUp(event: React.PointerEvent<HTMLElement>) {
      const s = start.current;
      start.current = null;
      if (!s || !s.locked) return;
      const velocity = s.dx / Math.max(1, event.timeStamp - s.t);
      const el = ref.current;
      const width = el?.offsetWidth ?? 300;
      if (el && (s.dx > width * 0.3 || velocity > 0.5)) {
        // Finish the slide from the finger's position; the open effect clears this next time.
        el.style.transition = "";
        el.style.transform = "translate3d(100%, 0, 0)";
        onClose();
        // Hand control back to the classes once the slide has finished (e.g. for a later resize
        // to desktop, where the sidebar must be visible).
        window.setTimeout(reset, 360);
      } else {
        reset();
      }
    },
    onPointerCancel() {
      start.current = null;
      reset();
    },
  };
}
