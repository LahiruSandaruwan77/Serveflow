"use client";

import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from "react";

import Link from "next/link";
import { usePathname } from "next/navigation";

import { Logo } from "@/components/ui/Logo";
import { cn } from "@/lib/cn";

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
 * - Tablet (768–1023px): navy page, logo on top, one white card. A "Log in | Create account"
 *   switch with a sliding pill sits at the top of the card; registration adds its progress bar.
 * - Phone and mini tablet (<768px): a dark band on top (logo, "Log in" on register, progress bar), the form below.
 *
 * Page content slides in from the side it comes from (`.sf-auth-swap`). Screens that are not the
 * forms (loading, workspace picker, no access) call `useAuthFramePlain()` to hide the switch and
 * the panel's call to action.
 */

type Progress = { current: number };
type FrameApi = { setProgress: (p: Progress | null) => void; setPlain: (plain: boolean) => void };

const FrameContext = createContext<FrameApi | null>(null);

/** Registration reports its current step so the panel, band and card show the same progress. */
export function useAuthFrameProgress(current: number) {
  const api = useContext(FrameContext);
  useEffect(() => {
    api?.setProgress({ current });
  }, [api, current]);
  useEffect(() => () => api?.setProgress(null), [api]);
}

/** For non-form screens: hides the tablet switch and the panel's call to action while mounted. */
export function useAuthFramePlain() {
  const api = useContext(FrameContext);
  useEffect(() => {
    api?.setPlain(true);
    return () => api?.setPlain(false);
  }, [api]);
}

export function AuthFrame({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const mode = pathname.startsWith("/register") ? "register" : "login";
  const [progress, setProgress] = useState<Progress | null>(null);
  const [plain, setPlain] = useState(false);
  const api = useMemo<FrameApi>(() => ({ setProgress, setPlain }), []);
  const current = progress?.current ?? 0;
  const register = mode === "register";

  return (
    <FrameContext.Provider value={api}>
      <main className="flex min-h-dvh flex-col bg-white md:bg-[#0f172a] desk:bg-white">
        {/* Phone and mini tablet: dark band. */}
        <header className="rounded-b-[var(--sf-dashboard-canvas-radius)] bg-[#0f172a] px-5 pb-6 pt-[calc(env(safe-area-inset-top)+1.25rem)] text-white md:hidden">
          <div className="flex items-center justify-between gap-4">
            <Logo tone="light" />
            {register && (
              <Link href="/login" className="rounded text-sm font-semibold text-[#93c5fd] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-accent">
                Log in
              </Link>
            )}
          </div>
          {register && (
            <div className="mt-5">
              <StepProgress steps={REGISTER_STEP_LABELS} current={current} />
            </div>
          )}
        </header>

        {/* Tablet: logo above the card. */}
        <div className="hidden justify-center pb-8 pt-[calc(env(safe-area-inset-top)+2.5rem)] md:flex desk:hidden">
          <Logo tone="light" />
        </div>

        {/* Desktop: the sliding panel. */}
        <aside
          className="fixed inset-y-0 left-0 z-10 hidden w-[40%] p-3 transition-transform duration-[560ms] ease-[var(--sf-ease-in-out)] desk:block"
          style={{ transform: register ? "translate3d(150%, 0, 0)" : "translate3d(0, 0, 0)" }}
        >
          <div className="flex h-full flex-col overflow-hidden rounded-[28px] bg-[#0f172a] p-10 text-white">
            <Logo tone="light" />
            <div className="relative flex-1">
              <PanelPane show={!register}>
                <p className="max-w-[16ch] text-[34px] font-bold leading-[1.12] tracking-[-0.03em]">
                  Every order, table and branch in one place.
                </p>
                {!plain && (
                  <div className="mt-10">
                    <p className="text-sm text-[#94a3b8]">New to Serveflow?</p>
                    <PanelLink href="/register">Create a business account</PanelLink>
                  </div>
                )}
              </PanelPane>
              <PanelPane show={register}>
                <p className="mb-10 text-[28px] font-bold leading-tight tracking-[-0.03em]">Set up your business</p>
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
          className={cn(
            "flex flex-1 flex-col px-5 pb-[calc(env(safe-area-inset-bottom)+1.25rem)] pt-8 md:px-6 md:pb-8 md:pt-0 desk:px-12 desk:pb-6 desk:pt-10",
            register ? "desk:mr-[40%]" : "desk:ml-[40%]",
          )}
        >
          <div
            className={cn(
              "@container mx-auto w-full md:max-w-[560px] md:rounded-[24px] md:bg-white md:p-8 md:shadow-[0_24px_60px_rgba(2,6,23,0.35)]",
              "desk:my-auto desk:rounded-none desk:bg-transparent desk:p-0 desk:shadow-none",
              register ? "max-w-[560px] desk:max-w-[560px]" : "max-w-[400px] desk:max-w-[400px]",
            )}
          >
            {!plain && (
              <div className="mb-8 hidden md:block desk:hidden">
                <ModeSwitch register={register} />
                {register && (
                  <div className="mt-6">
                    <StepProgress tone="light" steps={REGISTER_STEP_LABELS} current={current} />
                  </div>
                )}
              </div>
            )}
            <div key={mode} className="sf-auth-swap" data-to={mode}>
              {children}
            </div>
          </div>
          <p className="mt-auto pt-10 text-center text-xs text-[#94a3b8] md:text-[#64748b] desk:text-[#94a3b8]">
            Powered by <span className="font-semibold text-muted md:text-[#94a3b8] desk:text-muted">Serveflow</span>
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

/** Tablet: "Log in | Create account" with one pill that slides to the current side. */
function ModeSwitch({ register }: { register: boolean }) {
  return (
    <nav aria-label="Log in or create an account" className="relative grid grid-cols-2 rounded-xl bg-surface-2 p-1">
      <span
        aria-hidden
        className="absolute inset-y-1 left-1 w-[calc(50%-0.25rem)] rounded-[10px] bg-white shadow-[0_1px_3px_rgba(15,23,42,0.12)] transition-transform duration-[var(--sf-duration-rail)] ease-sf-drawer"
        style={{ transform: register ? "translate3d(100%, 0, 0)" : "translate3d(0, 0, 0)" }}
      />
      {(
        [
          ["/login", "Log in", !register],
          ["/register", "Create account", register],
        ] as const
      ).map(([href, label, active]) => (
        <Link
          key={href}
          href={href}
          aria-current={active ? "page" : undefined}
          className={cn(
            "relative grid h-11 place-items-center rounded-[10px] text-sm font-semibold transition-colors duration-200 focus-visible:outline-none focus-visible:ring-[3px] focus-visible:ring-brand-accent/30",
            active ? "text-ink" : "text-muted hover:text-ink",
          )}
        >
          {label}
        </Link>
      ))}
    </nav>
  );
}
