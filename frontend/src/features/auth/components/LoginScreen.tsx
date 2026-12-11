"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";

import { useRouter } from "next/navigation";

import { Button, ButtonLink } from "@/components/ui/Button";
import { PasswordField, TextField } from "@/components/ui/Field";
import { FormAlert } from "@/components/ui/FormAlert";
import { Icon } from "@/components/ui/Icon";
import { ApiError } from "@/lib/api/client";
import { errorMessage, fieldErrors } from "@/lib/api/problem";

import { useAuth } from "../AuthProvider";
import {
  CHANGE_PASSWORD_PATH,
  forcedPasswordRedirect,
  landingFor,
  loginNotice,
  safeNext,
  type Landing,
} from "../landing";
import type { Me } from "../types";
import { AuthSwitchLink, useAuthFramePlain } from "./AuthFrame";
import { AuthHeading, AuthLoading } from "./AuthLayout";
import { MustChangePasswordNotice } from "./MustChangePasswordNotice";
import { WorkspaceList } from "./WorkspacePicker";

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

type Values = { email: string; password: string };
type Errors = Partial<Record<keyof Values, string>>;

function validate(values: Values): Errors {
  const errors: Errors = {};
  if (!values.email.trim()) errors.email = "Enter your email address.";
  else if (!EMAIL_PATTERN.test(values.email.trim())) errors.email = "Enter an email like name@restaurant.lk.";
  if (!values.password) errors.password = "Enter your password.";
  return errors;
}

function destination(me: Me, next: string | null): Landing {
  const target = safeNext(next);
  // A user with a temporary password is held on the change page first (FR-071).
  if (target) return { kind: "redirect", href: forcedPasswordRedirect(me, target) ?? target };
  if (me.mustChangePassword) return { kind: "redirect", href: CHANGE_PASSWORD_PATH };
  return landingFor(me);
}

/**
 * `/login` (FR-001, FR-003, FR-070). Ported from design/demo-ui AUTH-01 and AUTH-06. Renders the
 * form only; `AuthFrame` (the (auth) layout) draws the dark panel, phone band and tablet card.
 */
export function LoginScreen({ next, notice }: { next: string | null; notice?: string | null }) {
  const { status, me, login, logout } = useAuth();
  const router = useRouter();

  const landing = status === "authenticated" && me ? destination(me, next) : null;
  const redirectTo = landing?.kind === "redirect" ? landing.href : null;

  useEffect(() => {
    if (redirectTo) router.replace(redirectTo);
  }, [redirectTo, router]);

  if (status === "loading") return <AuthLoading label="Checking your session…" />;
  if (redirectTo) return <AuthLoading label="Opening Serveflow…" />;
  if (me && landing?.kind === "choose-tenant") return <ChooseWorkspace me={me} onLogout={logout} />;
  if (me && landing?.kind === "no-access") return <NoRestaurantAccess onLogout={logout} />;
  return (
    <LoginForm onLogin={login} sessionUnavailable={status === "unavailable"} notice={loginNotice(notice)} />
  );
}

function LoginForm({
  onLogin,
  sessionUnavailable,
  notice,
}: {
  onLogin: (email: string, password: string) => Promise<Me>;
  sessionUnavailable: boolean;
  /** Success banner after a password reset or joining a team. */
  notice: string | null;
}) {
  const [values, setValues] = useState<Values>({ email: "", password: "" });
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const emailRef = useRef<HTMLInputElement>(null);
  const passwordRef = useRef<HTMLInputElement>(null);

  const update = (field: keyof Values) => (event: React.ChangeEvent<HTMLInputElement>) => {
    setValues((v) => ({ ...v, [field]: event.target.value }));
    if (errors[field]) setErrors((e) => ({ ...e, [field]: undefined }));
  };

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (pending) return;
    const found = validate(values);
    setErrors(found);
    setFormError(null);
    if (found.email) return emailRef.current?.focus();
    if (found.password) return passwordRef.current?.focus();

    setPending(true);
    try {
      await onLogin(values.email.trim(), values.password);
      // The provider now holds `me`; LoginScreen re-renders and routes.
    } catch (error) {
      const fields = fieldErrors(error) as Errors;
      setErrors(fields);
      if (!fields.email && !fields.password) setFormError(errorMessage(error));
      if (error instanceof ApiError && error.code === "INVALID_CREDENTIALS") {
        setValues((v) => ({ ...v, password: "" }));
        passwordRef.current?.focus();
      }
      setPending(false);
    }
  }

  return (
    <>
      <AuthHeading title="Welcome back" />
      <form onSubmit={submit} noValidate className="sf-stagger flex flex-col gap-4">
        {notice && !formError && <FormAlert tone="success">{notice}</FormAlert>}
        <FormAlert tone="error">{formError}</FormAlert>
        {sessionUnavailable && !formError && (
          <FormAlert tone="warning">We couldn&apos;t check your saved session. You can still sign in.</FormAlert>
        )}
        <TextField
          ref={emailRef}
          label="Email address"
          name="email"
          type="email"
          autoComplete="username"
          inputMode="email"
          autoCapitalize="none"
          spellCheck={false}
          placeholder="you@restaurant.lk"
          value={values.email}
          onChange={update("email")}
          error={errors.email}
          required
        />
        <PasswordField
          ref={passwordRef}
          label="Password"
          name="password"
          autoComplete="current-password"
          value={values.password}
          onChange={update("password")}
          error={errors.password}
          required
        />
        <Button type="submit" size="lg" block pending={pending} pendingLabel="Signing in…" className="mt-2">
          Sign in
        </Button>
        {/* Desktop switches from the panel instead. */}
        <p className="mt-2 text-center text-sm text-muted desk:hidden">
          New to Serveflow?{" "}
          <AuthSwitchLink
            href="/register"
            className="rounded font-semibold text-brand underline-offset-4 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-accent"
          >
            Create a business account
          </AuthSwitchLink>
        </p>
      </form>
    </>
  );
}

function ChooseWorkspace({ me, onLogout }: { me: Me; onLogout: () => Promise<void> }) {
  useAuthFramePlain();
  return (
    <>
      <AuthHeading title="Choose a workspace" />
      {me.mustChangePassword && <MustChangePasswordNotice className="mb-5" />}
      <WorkspaceList memberships={me.memberships} className="sf-stagger" />
      <SignedInAs me={me} onLogout={onLogout} />
    </>
  );
}

function NoRestaurantAccess({ onLogout }: { onLogout: () => Promise<void> }) {
  useAuthFramePlain();
  return (
    <div className="text-center">
        <i className="mx-auto mb-5 grid h-14 w-14 place-items-center rounded-2xl bg-brand-subtle text-brand">
          <Icon name="store" size={24} />
        </i>
        <h1 className="text-[22px] font-bold tracking-[-0.02em]">No restaurant access yet</h1>
        <p className="mx-auto mt-2 max-w-sm text-[15px] leading-relaxed text-muted">
          Your account isn&apos;t linked to a restaurant. Ask the owner to invite you, or register
          your own business.
        </p>
        <div className="mt-7 flex flex-col gap-2.5 sm:flex-row sm:justify-center">
          <ButtonLink href="/register" variant="primary">
            Register a business
          </ButtonLink>
          <Button variant="outline" icon="logout" onClick={() => void onLogout()}>
            Log out
          </Button>
        </div>
    </div>
  );
}

function SignedInAs({ me, onLogout }: { me: Me; onLogout: () => Promise<void> }) {
  return (
    <div className="mt-7 flex items-center justify-between gap-3 border-t border-line pt-5 text-sm">
      <span className="min-w-0 truncate text-muted">
        Signed in as <b className="font-semibold text-ink">{me.email}</b>
      </span>
      <Button variant="ghost" size="sm" icon="logout" onClick={() => void onLogout()}>
        Log out
      </Button>
    </div>
  );
}
