"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  type MouseEvent,
  type ReactNode,
} from "react";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";

import { Logo } from "@/components/ui/Logo";
import { cn } from "@/lib/cn";

import {
  coverFromBand,
  isDesktop,
  playSplash,
  prefersReducedMotion,
  uncoverToBand,
  type OverlayParts,
} from "../authMotion";
import { REGISTER_STEP_LABELS } from "../registerSteps";
import { StepList, StepProgress } from "./Stepper";

/*
 * One frame for /login and /register, mounted in the (auth) layout so it stays put while the URL
 * changes. Built from design/demo-ui `Auth`: the dark AUTH-01 panel and the white AUTH-04 form.
 *
 * - Desktop (1024px+): a floating dark panel takes 40% of the width. On /login it sits left of
 *   the form; on /register it slides across to the right (transform only, ease-in-out) and the
 *   form appears on the left. Its content crossfades: the login pitch and "Create a business
 *   account", or the registration steps and "Log in".
 * - Phones and tablets (<1024px): the mobile layout. A dark band on top (logo, "Log in" on
 *   register, progress bar) and the form on white below; on tablets the band content lines up
 *   with the form column.
 *
 * Motion (authMotion.ts): an opening splash once per session (full-screen navy with the logo,
 * which shrinks into the band or panel while the form rises in) and, on phones and tablets, a
 * "band dip" between login and register (`AuthSwitchLink`). On desktop the page content slides
 * in from the side it comes from (`.sf-auth-swap`). Screens that are not the
 * forms (loading, workspace picker, no access) call `useAuthFramePlain()` to hide the panel's call
 * to action.
 */

type Progress = { current: number };
type FrameApi = {
  setProgress: (p: Progress | null) => void;
  setPlain: (plain: boolean) => void;
  /** Starts the band dip to `href`; false when it does not apply (desktop, reduced motion). */
  dipTo: (href: string) => boolean;
};

const FrameContext = createContext<FrameApi | null>(null);

/** Registration reports its current step so the panel and the band show the same progress. */
export function useAuthFrameProgress(current: number) {
  const api = useContext(FrameContext);
  useEffect(() => {
    api?.setProgress({ current });
  }, [api, current]);
  useEffect(() => () => api?.setProgress(null), [api]);
}

/** For non-form screens: hides the panel's call to action while mounted. */
export function useAuthFramePlain() {
  const api = useContext(FrameContext);
  useEffect(() => {
    api?.setPlain(true);
    return () => api?.setPlain(false);
  }, [api]);
}

/** A link between /login and /register: on phones and tablets it runs the band dip first. */
export function AuthSwitchLink({
  href,
  className,
  children,
}: {
  href: string;
  className?: string;
  children: ReactNode;
}) {
  const api = useContext(FrameContext);
  const onClick = (event: MouseEvent<HTMLAnchorElement>) => {
    if (event.defaultPrevented || event.button !== 0) return;
    if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey)
      return;
    if (api?.dipTo(href)) event.preventDefault();
  };
  return (
    <Link href={href} className={className} onClick={onClick}>
      {children}
    </Link>
  );
}

export function AuthFrame({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const mode = pathname.startsWith("/register") ? "register" : "login";
  const [progress, setProgress] = useState<Progress | null>(null);
  const [plain, setPlain] = useState(false);
  const current = progress?.current ?? 0;
  const register = mode === "register";

  const overlayRef = useRef<HTMLDivElement>(null);
  const moveRef = useRef<HTMLDivElement>(null);
  const logoRef = useRef<HTMLDivElement>(null);
  const bandRef = useRef<HTMLElement>(null);
  const bandLogoRef = useRef<HTMLSpanElement>(null);
  const panelRef = useRef<HTMLDivElement>(null);
  const panelLogoRef = useRef<HTMLSpanElement>(null);
  const contentRef = useRef<HTMLElement>(null);
  const dipping = useRef(false);

  const parts = useCallback((): OverlayParts | null => {
    const desk = isDesktop();
    const target = desk ? panelRef.current : bandRef.current;
    const targetLogo = desk ? panelLogoRef.current : bandLogoRef.current;
    const [overlay, move, logo, content] = [
      overlayRef.current,
      moveRef.current,
      logoRef.current,
      contentRef.current,
    ];
    if (!overlay || !move || !logo || !content || !target || !targetLogo)
      return null;
    return { overlay, move, logo, target, targetLogo, content };
  }, []);

  // Opening splash: only when the inline script in the root layout flagged this page load.
  useLayoutEffect(() => {
    if (!document.documentElement.hasAttribute("data-sf-splash")) return;
    const p = parts();
    if (!p) {
      document.documentElement.removeAttribute("data-sf-splash");
      return;
    }
    return playSplash(p);
  }, [parts]);

  const dipTo = useCallback(
    (href: string) => {
      if (dipping.current || isDesktop() || prefersReducedMotion())
        return false;
      const p = parts();
      if (!p) return false;
      dipping.current = true;
      void coverFromBand(p).then(() => router.push(href));
      return true;
    },
    [parts, router],
  );

  // Band dip, second half: the new route is in the DOM (layout effect, before paint), so measure
  // its band and rise onto it.
  useLayoutEffect(() => {
    if (!dipping.current) return;
    const p = parts();
    const finish = () => {
      dipping.current = false;
    };
    if (p) void uncoverToBand(p).then(finish);
    else finish();
  }, [mode, parts]);

  const api = useMemo<FrameApi>(
    () => ({ setProgress, setPlain, dipTo }),
    [dipTo],
  );

  return (
    <FrameContext.Provider value={api}>
      <main className="flex min-h-dvh flex-col bg-white">
        {/* Splash and band-dip overlay; hidden unless authMotion shows it. */}
        <div
          ref={overlayRef}
          aria-hidden
          className="sf-splash fixed inset-0 z-50 bg-[#0f172a]"
        >
          <div ref={moveRef} className="absolute inset-0">
            <div className="absolute left-1/2 top-1/2 -translate-x-1/2 -translate-y-1/2">
              <div ref={logoRef} className="sf-splash-mark">
                <Logo tone="light" />
              </div>
            </div>
          </div>
        </div>

        {/* Phones and tablets: dark band. */}
        <header
          ref={bandRef}
          className="rounded-b-[var(--sf-dashboard-canvas-radius)] bg-[#0f172a] px-5 pb-6 pt-[calc(env(safe-area-inset-top)+1.25rem)] text-white md:px-8 md:pb-8 md:pt-[calc(env(safe-area-inset-top)+2rem)] desk:hidden"
        >
          <div
            className={cn(
              "mx-auto",
              register ? "max-w-[560px]" : "max-w-[400px]",
            )}
          >
            <div className="flex items-center justify-between gap-4">
              <span ref={bandLogoRef} className="inline-flex">
                <Logo tone="light" />
              </span>
              {register && (
                <AuthSwitchLink
                  href="/login"
                  className="rounded text-sm font-semibold text-[#93c5fd] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-accent"
                >
                  Log in
                </AuthSwitchLink>
              )}
            </div>
            {register && (
              <div className="mt-5">
                <StepProgress steps={REGISTER_STEP_LABELS} current={current} />
              </div>
            )}
          </div>
        </header>

        {/* Desktop: the sliding panel. */}
        <aside
          className="fixed inset-y-0 left-0 z-10 hidden w-[40%] p-3 transition-transform duration-[560ms] ease-[var(--sf-ease-in-out)] desk:block"
          style={{
            transform: register
              ? "translate3d(150%, 0, 0)"
              : "translate3d(0, 0, 0)",
          }}
        >
          <div
            ref={panelRef}
            className="flex h-full flex-col overflow-hidden rounded-[28px] bg-[#0f172a] p-10 text-white"
          >
            <span ref={panelLogoRef} className="inline-flex self-start">
              <Logo tone="light" />
            </span>
            <div className="relative flex-1">
              <PanelPane show={!register}>
                <p className="max-w-[16ch] text-[34px] font-bold leading-[1.12] tracking-[-0.03em]">
                  Every order, table and branch in one place.
                </p>
                {!plain && (
                  <div className="mt-10">
                    <p className="text-sm text-[#94a3b8]">New to Serveflow?</p>
                    <PanelLink href="/register">
                      Create a business account
                    </PanelLink>
                  </div>
                )}
              </PanelPane>
              <PanelPane show={register}>
                <p className="mb-10 text-[28px] font-bold leading-tight tracking-[-0.03em]">
                  Set up your business
                </p>
                <StepList steps={REGISTER_STEP_LABELS} current={current} />
                <div className="mt-10">
                  <p className="text-sm text-[#94a3b8]">Have an account?</p>
                  <PanelLink href="/login">Log in</PanelLink>
                </div>
              </PanelPane>
            </div>
          </div>
        </aside>

        <section
          ref={contentRef}
          className={cn(
            "sf-auth-content flex flex-1 flex-col px-5 pb-[calc(env(safe-area-inset-bottom)+1.25rem)] pt-8 md:px-8 md:pt-12 desk:px-12 desk:pb-6 desk:pt-10",
            register ? "desk:mr-[40%]" : "desk:ml-[40%]",
          )}
        >
          <div
            className={cn(
              "@container mx-auto w-full desk:my-auto",
              register ? "max-w-[560px]" : "max-w-[400px]",
            )}
          >
            <div key={mode} className="sf-auth-swap" data-to={mode}>
              {children}
            </div>
          </div>
          <p className="mt-auto pt-10 text-center text-xs text-[#94a3b8]">
            Powered by{" "}
            <span className="font-semibold text-muted">Serveflow</span>
          </p>
        </section>
      </main>
    </FrameContext.Provider>
  );
}

function PanelPane({ show, children }: { show: boolean; children: ReactNode }) {
  return (
    <div
      aria-hidden={!show}
      inert={!show}
      className={cn(
        "absolute inset-0 flex flex-col justify-center transition-opacity duration-300 ease-sf-out",
        show ? "opacity-100 delay-200" : "pointer-events-none opacity-0",
      )}
    >
      {children}
    </div>
  );
}

function PanelLink({ href, children }: { href: string; children: ReactNode }) {
  return (
    <Link
      href={href}
      className="mt-3 inline-flex h-12 items-center rounded-control border border-white/25 px-5 text-[15px] font-semibold text-white transition-[background-color,transform] duration-[var(--sf-duration-press)] ease-sf-out hover:bg-white/10 focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/50 active:scale-[0.98]"
    >
      {children}
    </Link>
  );
}
